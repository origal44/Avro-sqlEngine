package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

public record BoundUnary(UnaryOperator op, BoundExpr operand, SqlType type, boolean nullable) implements BoundExpr {
}
