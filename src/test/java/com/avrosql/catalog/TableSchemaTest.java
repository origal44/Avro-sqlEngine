package com.avrosql.catalog;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TableSchemaTest {

    private static final Column NAME = new Column("name", SqlType.STRING, false, 0);
    private static final Column AGE = new Column("age", SqlType.INT, true, 1);

    @Test
    void findIgnoresCase() {
        TableSchema schema = new TableSchema(List.of(NAME, AGE));
        assertEquals(Optional.of(AGE), schema.find("AGE"));
        assertEquals(Optional.of(NAME), schema.find("name"));
        assertEquals(Optional.empty(), schema.find("phone"));
    }

    @Test
    void rejectsNamesThatDifferOnlyByCase() {
        assertThrows(IllegalArgumentException.class,
                () -> new TableSchema(List.of(NAME, new Column("Name", SqlType.INT, false, 1))));
    }

    @Test
    void indexMustMatchThePlaceInTheRow() {
        assertThrows(IllegalArgumentException.class, () -> new TableSchema(List.of(AGE)));
    }

    @Test
    void nullIsNotAColumnType() {
        assertThrows(IllegalArgumentException.class, () -> new Column("x", SqlType.NULL, true, 0));
    }
}
