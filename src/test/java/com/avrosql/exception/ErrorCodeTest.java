package com.avrosql.exception;

import com.avrosql.lexer.Lexer;
import com.avrosql.lexer.exception.LexicalException;
import com.avrosql.parser.Parser;
import com.avrosql.parser.ast.SelectStatement;
import com.avrosql.parser.exception.SyntaxException;
import com.avrosql.validator.StubCatalog;
import com.avrosql.validator.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeTest {

    private static QueryException failure(String sql) {
        return assertThrows(QueryException.class, () -> new Parser(new Lexer(sql).tokenize()).parse());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "SELECT # FROM t;                          | UNEXPECTED_CHARACTER",
            "SELECT 'abc FROM t;                       | UNTERMINATED_STRING",
            "SELECT a t;                               | UNEXPECTED_TOKEN",
            "SELECT FROM t;                            | EXPECTED_EXPRESSION",
            "SELECT a FROM t LIMIT 2.5;                | EXPECTED_INTEGER",
            "SELECT 99999999999999999999 FROM t;       | NUMBER_TOO_LARGE",
            "SELECT a FROM t WHERE a < b < c;          | CHAINED_COMPARISON",
            "SELECT a FROM t WHERE a NOT = 1;          | EXPECTED_AFTER_NOT",
            "SELECT LENGTH(a) FROM t;                  | UNKNOWN_FUNCTION"})
    void everyLexerAndParserErrorHasACode(String sql, ErrorCode code) {
        assertEquals(code, failure(sql).code());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "SELECT a FROM missing;                            | TABLE_NOT_FOUND",
            "SELECT phone FROM users;                          | UNKNOWN_COLUMN",
            "SELECT age AS x, name AS x FROM users ORDER BY x; | AMBIGUOUS_COLUMN",
            "SELECT tags FROM users;                           | UNSUPPORTED_COLUMN_TYPE",
            "SELECT name + 5 FROM users;                       | TYPE_MISMATCH",
            "SELECT name, COUNT(*) FROM users;                 | NOT_GROUPED",
            "SELECT name FROM users WHERE COUNT(*) > 2;        | AGGREGATE_IN_WHERE",
            "SELECT city FROM users GROUP BY COUNT(*);         | AGGREGATE_IN_GROUP_BY",
            "SELECT COUNT(SUM(age)) FROM users;                | NESTED_AGGREGATE",
            "SELECT DISTINCT name FROM users ORDER BY age;     | ORDER_BY_NOT_IN_SELECT"})
    void everyValidatorErrorHasACode(String sql, ErrorCode code) {
        SelectStatement statement = new Parser(new Lexer(sql).tokenize()).parse();
        Validator validator = new Validator(new StubCatalog());
        assertEquals(code, assertThrows(QueryException.class, () -> validator.validate(statement)).code());
    }

    @Test
    void lexerAndParserErrorsShareTheBaseClass() {
        QueryException lexical = failure("SELECT # FROM t;");
        assertInstanceOf(LexicalException.class, lexical);
        assertEquals(1, lexical.line());
        assertEquals(8, lexical.column());

        QueryException syntax = failure("SELECT a FROM t\nWHERE ;");
        assertInstanceOf(SyntaxException.class, syntax);
        assertEquals(2, syntax.line());
        assertEquals(7, syntax.column());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "SELECT # FROM t;     | Unexpected character '#'                    | 1 | 8",
            "SELECT 'abc FROM t;  | Unterminated string                         | 1 | 8",
            "SELECT a FROM t WHERE ; | Expected an expression but found ';' (SEMICOLON) | 1 | 23"})
    void messageIsProblemFollowedByPosition(String sql, String problem, int line, int column) {
        QueryException e = failure(sql);
        assertEquals(problem, e.problem());
        assertEquals(problem + " at line " + line + ", column " + column, e.getMessage());
    }
}
