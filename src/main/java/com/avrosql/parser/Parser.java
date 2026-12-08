package com.avrosql.parser;

import com.avrosql.lexer.token.Token;
import com.avrosql.lexer.token.TokenType;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.OrderItem;
import com.avrosql.parser.ast.SelectItem;
import com.avrosql.parser.ast.SelectStatement;
import com.avrosql.parser.exception.SyntaxException;
import com.avrosql.parser.exception.SyntaxRuntimeException;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

// Reads the clauses of a SELECT; expressions inside them go to ExpressionParser.
public final class Parser {

    private final TokenCursor cursor;
    private final ExpressionParser expressions;

    public Parser(List<Token> tokens) {
        this.cursor = new TokenCursor(tokens);
        this.expressions = new ExpressionParser(cursor);
    }

    public SelectStatement parse() throws SyntaxException {
        try {
            return parseSelect();
        } catch (SyntaxRuntimeException e) {
            // parse methods throw the unchecked one, callers get the checked one
            throw e.getCause();
        }
    }

    // one step per clause, in the order SQL writes them
    private SelectStatement parseSelect() {
        cursor.expect(TokenType.SELECT);
        boolean distinct = cursor.match(TokenType.DISTINCT);
        boolean selectAll = cursor.match(TokenType.STAR);
        List<SelectItem> items = selectAll ? List.of() : cursor.commaSeparated(this::parseSelectItem);
        String table = parseFrom();
        Optional<Expr> where = parseCondition(TokenType.WHERE);
        List<Expr> groupBy = parseByList(TokenType.GROUP, expressions::parse);
        // HAVING without GROUP BY is allowed: the whole table is then one group
        Optional<Expr> having = parseCondition(TokenType.HAVING);
        List<OrderItem> orderBy = parseByList(TokenType.ORDER, this::parseOrderItem);
        Optional<Long> limit = parseOptionalNumber(TokenType.LIMIT);
        // a lone OFFSET is left unread, so expectEndOfQuery rejects it
        Optional<Long> offset = limit.isPresent() ? parseOptionalNumber(TokenType.OFFSET) : Optional.empty();
        expectEndOfQuery();
        return new SelectStatement(distinct, selectAll, items, table, where, groupBy, having, orderBy, limit, offset);
    }

    // AS is required, so a forgotten comma ("name age") stays an error
    private SelectItem parseSelectItem() {
        Expr expression = expressions.parse();
        if (!cursor.match(TokenType.AS)) {
            return SelectItem.of(expression);
        }
        return SelectItem.as(expression, cursor.expect(TokenType.IDENTIFIER).text());
    }

    private String parseFrom() {
        cursor.expect(TokenType.FROM);
        return cursor.expect(TokenType.IDENTIFIER).text();
    }

    // WHERE and HAVING: an optional keyword followed by one condition
    private Optional<Expr> parseCondition(TokenType keyword) {
        if (!cursor.match(keyword)) {
            return Optional.empty();
        }
        return Optional.of(expressions.parse());
    }

    // GROUP BY and ORDER BY: an optional "<keyword> BY" followed by a list
    private <T> List<T> parseByList(TokenType keyword, Supplier<T> parseItem) {
        if (!cursor.match(keyword)) {
            return List.of();
        }
        cursor.expect(TokenType.BY);
        return cursor.commaSeparated(parseItem);
    }

    // ASC is the default, so it's optional
    private OrderItem parseOrderItem() {
        Expr expression = expressions.parse();
        if (cursor.match(TokenType.DESC)) {
            return OrderItem.desc(expression);
        }
        cursor.match(TokenType.ASC);
        return OrderItem.asc(expression);
    }

    // LIMIT and OFFSET: an optional keyword followed by a plain whole number, not an expression
    private Optional<Long> parseOptionalNumber(TokenType keyword) {
        if (!cursor.match(keyword)) {
            return Optional.empty();
        }
        return Optional.of(Literals.wholeNumber(cursor.expect(TokenType.NUMBER)));
    }

    private void expectEndOfQuery() {
        cursor.expect(TokenType.SEMICOLON);
        cursor.expect(TokenType.EOF);
    }
}
