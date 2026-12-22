package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

public record BoundBetween(BoundExpr value, BoundExpr low, BoundExpr high, SqlType type, boolean nullable)
        implements BoundExpr {
}
