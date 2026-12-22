package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

// index is the column's place in the table's row.
public record BoundColumnRef(String name, int index, SqlType type, boolean nullable) implements BoundExpr {
}
