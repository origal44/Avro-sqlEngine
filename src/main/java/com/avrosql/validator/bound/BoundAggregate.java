package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

import java.util.Optional;

// COUNT(*) has no argument.
public record BoundAggregate(AggregateFunction function, Optional<BoundExpr> argument, SqlType type, boolean nullable)
        implements BoundExpr {
}
