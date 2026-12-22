package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

import java.util.List;

public record BoundIn(BoundExpr value, List<BoundExpr> values, SqlType type, boolean nullable) implements BoundExpr {

    public BoundIn {
        values = List.copyOf(values);
    }
}
