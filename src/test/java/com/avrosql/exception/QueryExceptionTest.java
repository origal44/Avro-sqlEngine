package com.avrosql.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QueryExceptionTest {

    private static QueryException at(int line, int column) {
        return new QueryException(ErrorCode.UNEXPECTED_TOKEN, "Something is wrong", line, column) {
        };
    }

    @Test
    void messageEndsWithTheKnownPosition() {
        assertEquals("Something is wrong at line 2, column 7", at(2, 7).getMessage());
    }

    @Test
    void messageLeavesOutAnUnknownPosition() {
        QueryException e = at(0, 0);
        assertEquals("Something is wrong", e.getMessage());
        assertEquals("Something is wrong", e.problem());
        assertEquals(0, e.line());
        assertEquals(0, e.column());
    }
}
