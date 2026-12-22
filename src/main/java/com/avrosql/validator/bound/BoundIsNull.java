package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

public record BoundIsNull(BoundExpr operand, SqlType type, boolean nullable) implements BoundExpr {
}
