package com.avrosql.parser;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.token.Token;
import com.avrosql.lexer.token.TokenType;
import com.avrosql.parser.ast.Aggregate;
import com.avrosql.parser.ast.Between;
import com.avrosql.parser.ast.Binary;
import com.avrosql.parser.ast.ColumnRef;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.In;
import com.avrosql.parser.ast.IsNull;
import com.avrosql.parser.ast.Literal;
import com.avrosql.parser.ast.Position;
import com.avrosql.parser.ast.Unary;
import com.avrosql.parser.exception.SyntaxException;
import com.avrosql.parser.exception.SyntaxRuntimeException;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

// Precedence climbing: parses one expression and stops at the first token that can't continue it.
final class ExpressionParser {

    private static final String EXPECTED_EXPRESSION = "Expected an expression but found %s";
    private static final String CHAINED_COMPARISON = "Comparisons can't be chained: found %s";
    private static final String EXPECTED_AFTER_NOT = "Expected IN, LIKE or BETWEEN but found %s";
    private static final String UNKNOWN_FUNCTION = "Unknown function '%s'";

    private final TokenCursor cursor;

    ExpressionParser(TokenCursor cursor) {
        this.cursor = cursor;
    }

    Expr parse() {
        return parse(Precedence.NONE);
    }

    // reads operators that bind tighter than min; the rest go back to the caller
    private Expr parse(Precedence min) {
        Expr left = parsePrefix();
        // strict: the same precedence goes back too, so a - b - c is (a - b) - c
        while (Precedence.of(cursor.peek()).tighterThan(min)) {
            Token operator = cursor.advance();
            left = parseInfix(left, operator);
            rejectChainedComparison(operator);
        }
        return left;
    }

    private Expr parseInfix(Expr left, Token operator) {
        return switch (operator.type()) {
            case IS -> parseIsNull(left, operator);
            case BETWEEN -> parseBetween(left, operator);
            case IN -> parseIn(left, operator);
            case NOT -> parseInfixNot(left, operator);
            default -> new Binary(left, operator.type(), parse(Precedence.of(operator)), at(operator));
        };
    }

    // a < b < c would compare a boolean with c
    private void rejectChainedComparison(Token operator) {
        Token next = cursor.peek();
        if (Precedence.of(operator) == Precedence.COMPARISON && Precedence.of(next) == Precedence.COMPARISON) {
            throw SyntaxRuntimeException.of(ErrorCode.CHAINED_COMPARISON,
                    CHAINED_COMPARISON.formatted(SyntaxException.describe(next)), next);
        }
    }

    // postfix: no right side, only the fixed words [NOT] NULL
    // NOT gives the position of the Unary, IS the position of the IsNull
    private Expr parseIsNull(Expr operand, Token is) {
        Token not = cursor.peek();
        boolean negated = cursor.match(TokenType.NOT);
        cursor.expect(TokenType.NULL);
        Expr isNull = new IsNull(operand, at(is));
        return negated ? new Unary(TokenType.NOT, isNull, at(not)) : isNull;
    }

    // bounds stop below AND, so the first AND is the separator and a later one stays logical
    private Expr parseBetween(Expr value, Token between) {
        Expr low = parse(Precedence.COMPARISON);
        cursor.expect(TokenType.AND);
        Expr high = parse(Precedence.COMPARISON);
        return new Between(value, low, high, at(between));
    }

    private Expr parseIn(Expr value, Token in) {
        cursor.expect(TokenType.LEFT_PAREN);
        List<Expr> values = cursor.commaSeparated(this::parse);
        cursor.expect(TokenType.RIGHT_PAREN);
        return new In(value, values, at(in));
    }

    private Expr parseLike(Expr value, Token like) {
        return new Binary(value, TokenType.LIKE, parse(Precedence.COMPARISON), at(like));
    }

    // NOT after a left side, as in a NOT IN (...); a leading NOT is handled in parsePrefix
    private Expr parseInfixNot(Expr value, Token not) {
        Token keyword = cursor.peek();
        Expr negated = switch (keyword.type()) {
            case IN -> parseIn(value, cursor.advance());
            case LIKE -> parseLike(value, cursor.advance());
            case BETWEEN -> parseBetween(value, cursor.advance());
            default -> throw SyntaxRuntimeException.of(ErrorCode.EXPECTED_AFTER_NOT,
                    EXPECTED_AFTER_NOT.formatted(SyntaxException.describe(keyword)), keyword);
        };
        return new Unary(TokenType.NOT, negated, at(not));
    }

    // whatever can start an expression
    private Expr parsePrefix() {
        Token token = cursor.advance();
        return switch (token.type()) {
            case NUMBER -> new Literal(Literals.number(token), at(token));
            case STRING -> new Literal(Literals.unquote(token), at(token));
            case NULL -> new Literal(null, at(token));
            case TRUE -> new Literal(true, at(token));
            case FALSE -> new Literal(false, at(token));
            case IDENTIFIER -> parseColumnOrAggregate(token);
            case MINUS -> new Unary(TokenType.MINUS, parse(Precedence.UNARY_MINUS), at(token));
            case NOT -> new Unary(TokenType.NOT, parse(Precedence.NOT), at(token));
            case LEFT_PAREN -> parseParenthesized();
            default -> throw SyntaxRuntimeException.of(ErrorCode.EXPECTED_EXPRESSION,
                    EXPECTED_EXPRESSION.formatted(SyntaxException.describe(token)), token);
        };
    }

    // a name followed by '(' is a function call, otherwise a column
    private Expr parseColumnOrAggregate(Token name) {
        if (cursor.match(TokenType.LEFT_PAREN)) {
            return parseAggregate(name);
        }
        return new ColumnRef(name.text(), at(name));
    }

    // the '(' is already read; parentheses leave no node of their own
    private Expr parseParenthesized() {
        Expr inner = parse();
        cursor.expect(TokenType.RIGHT_PAREN);
        return inner;
    }

    // the '(' is already read
    private Expr parseAggregate(Token name) {
        Aggregate.Function function = aggregateFunction(name);
        Optional<Expr> argument = parseAggregateArgument(function);
        cursor.expect(TokenType.RIGHT_PAREN);
        return new Aggregate(function, argument, at(name));
    }

    // COUNT(*) has no argument
    private Optional<Expr> parseAggregateArgument(Aggregate.Function function) {
        if (function == Aggregate.Function.COUNT && cursor.match(TokenType.STAR)) {
            return Optional.empty();
        }
        return Optional.of(parse());
    }

    private static Aggregate.Function aggregateFunction(Token name) {
        try {
            return Aggregate.Function.valueOf(name.text().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw SyntaxRuntimeException.of(ErrorCode.UNKNOWN_FUNCTION, UNKNOWN_FUNCTION.formatted(name.text()),
                    name);
        }
    }

    private static Position at(Token token) {
        return new Position(token.line(), token.column());
    }
}
