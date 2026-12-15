package com.avrosql.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Each row lists its values in the same order as columns. A value may be null (SQL NULL).
public record QueryResult(List<Column> columns, List<List<Object>> rows) {

    public QueryResult {
        columns = List.copyOf(columns);
        List<List<Object>> copied = new ArrayList<>(rows.size());
        for (List<Object> row : rows) {
            if (row.size() != columns.size()) {
                throw new IllegalArgumentException(
                        "row has %d values but there are %d columns".formatted(row.size(), columns.size()));
            }
            // List.copyOf rejects null values, which SQL rows need.
            copied.add(Collections.unmodifiableList(new ArrayList<>(row)));
        }
        rows = Collections.unmodifiableList(copied);
    }
}
