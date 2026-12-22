package com.avrosql.validator;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.Lexer;
import com.avrosql.parser.Parser;
import com.avrosql.validator.bound.BoundExpr;
import com.avrosql.validator.bound.BoundSelect;

import static org.junit.jupiter.api.Assertions.*;

// Shared by the Validate...Test classes.
final class Validation {

    private Validation() {
    }

    static BoundSelect validate(String sql) {
        return new Validator(new StubCatalog()).validate(new Parser(new Lexer(sql).tokenize()).parse());
    }

    static BoundExpr output(String sql, int column) {
        return validate(sql).columns().get(column).expression();
    }

    static BoundExpr where(String condition) {
        return validate("SELECT name FROM users WHERE " + condition + ";").where().orElseThrow();
    }

    // '^' marks where the error must point; it is removed before the query runs
    static void assertFails(ErrorCode code, String markedSql) {
        int marker = markedSql.indexOf('^');
        assertTrue(marker >= 0, "no ^ in: " + markedSql);
        String before = markedSql.substring(0, marker);
        SemanticException e = assertThrows(SemanticException.class, () -> validate(markedSql.replace("^", "")));
        assertEquals(code, e.code(), e.getMessage());
        assertEquals(before.chars().filter(c -> c == '\n').count() + 1, e.line());
        assertEquals(marker - before.lastIndexOf('\n'), e.column());
    }
}
