package com.avrosql.catalog;

import java.util.Objects;

// index is the column's place in the table's row, starting at 0.
public record Column(String name, SqlType type, boolean nullable, int index) {

    public Column {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        if (type == SqlType.NULL) {
            throw new IllegalArgumentException("a column can't have type NULL: " + name);
        }
    }
}
