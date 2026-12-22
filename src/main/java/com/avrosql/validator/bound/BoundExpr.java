package com.avrosql.validator.bound;

import com.avrosql.catalog.SqlType;

// No positions: two uses of the same expression must be equal.
public sealed interface BoundExpr permits BoundColumnRef, BoundGroupKey, BoundLiteral, BoundBinary, BoundUnary,
        BoundIsNull, BoundBetween, BoundIn, BoundAggregate {

    SqlType type();

    boolean nullable();
}
