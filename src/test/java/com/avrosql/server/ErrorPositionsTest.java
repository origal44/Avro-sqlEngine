package com.avrosql.server;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ErrorPositionsTest {

    @Test
    void firstLineIsTheColumn() {
        assertEquals(5, ErrorPositions.offset("SELECT a", 1, 5));
    }

    @Test
    void laterLinesAddEarlierLineLengths() {
        assertEquals(6, ErrorPositions.offset("ab\ncd", 2, 3));
    }

    @Test
    void carriageReturnCountsAsACharacter() {
        assertEquals(5, ErrorPositions.offset("ab\r\ncd", 2, 1));
    }

    @Test
    void unknownPositionIsNull() {
        assertNull(ErrorPositions.offset("SELECT a", 0, 0));
    }

    @Test
    void lineBeyondTheTextIsNull() {
        assertNull(ErrorPositions.offset("SELECT a", 3, 1));
    }
}
