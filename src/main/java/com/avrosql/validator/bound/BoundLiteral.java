package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

// The value's Java class matches the type: Integer for INT, Long for LONG, null for NULL.
public record BoundLiteral(Object value, SqlType type, boolean nullable) implements BoundExpr {
}
