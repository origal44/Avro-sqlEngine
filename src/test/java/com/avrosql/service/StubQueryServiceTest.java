package com.avrosql.service;

import com.avrosql.lexer.exception.LexicalRuntimeException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StubQueryServiceTest {

    private final QueryService service = new StubQueryService();

    @Test
    void validQueryReturnsTheSampleResult() {
        assertSame(StubQueryService.SAMPLE, service.execute("SELECT name FROM users;"));
    }

    @Test
    void unterminatedStringComesFromTheRealLexer() {
        var e = assertThrows(LexicalRuntimeException.class, () -> service.execute("SELECT 'oops FROM t"));
        assertEquals(1, e.line());
        assertEquals(8, e.column());
    }

    @Test
    void unexpectedCharacterComesFromTheRealLexer() {
        var e = assertThrows(LexicalRuntimeException.class, () -> service.execute("SELECT # FROM t"));
        assertEquals('#', e.character());
        assertEquals(8, e.column());
    }
}
