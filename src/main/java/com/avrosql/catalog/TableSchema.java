package com.avrosql.catalog;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public record TableSchema(List<Column> columns) {

    public TableSchema {
        columns = List.copyOf(columns);
        Set<String> names = new HashSet<>();
        for (int i = 0; i < columns.size(); i++) {
            Column column = columns.get(i);
            if (column.index() != i) {
                throw new IllegalArgumentException("column '%s' is at %d but has index %d"
                        .formatted(column.name(), i, column.index()));
            }
            // Avro allows both "Name" and "name", but find() couldn't tell them apart
            if (!names.add(column.name().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("duplicate column name: " + column.name());
            }
        }
    }

    public Optional<Column> find(String name) {
        return columns.stream().filter(column -> column.name().equalsIgnoreCase(name)).findFirst();
    }
}
