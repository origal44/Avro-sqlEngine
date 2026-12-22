package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

// The value of BoundSelect.groupBy().get(index) for the current group.
public record BoundGroupKey(int index, SqlType type, boolean nullable) implements BoundExpr {
}
