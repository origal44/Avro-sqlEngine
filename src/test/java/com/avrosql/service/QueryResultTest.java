package com.avrosql.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QueryResultTest {

    private static final List<Column> TWO = List.of(
            new Column("a", "STRING", true), new Column("b", "LONG", false));

    @Test
    void rowsMayHoldNull() {
        var result = new QueryResult(TWO, List.of(Arrays.asList(null, 1L)));
        assertNull(result.rows().get(0).get(0));
    }

    @Test
    void rowWithWrongWidthIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new QueryResult(TWO, List.of(List.of("only one"))));
    }

    @Test
    void rowsAreCopied() {
        var row = new ArrayList<Object>(List.of("x", 1L));
        var result = new QueryResult(TWO, List.of(row));
        row.set(0, "changed");
        assertEquals("x", result.rows().get(0).get(0));
    }

    @Test
    void rowsCannotBeModified() {
        var result = new QueryResult(TWO, List.of(List.of("x", 1L)));
        assertThrows(UnsupportedOperationException.class, () -> result.rows().get(0).set(0, "y"));
    }
}
