package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

public record BoundBinary(BoundExpr left, BinaryOperator op, BoundExpr right, SqlType type, boolean nullable)
        implements BoundExpr {
}
