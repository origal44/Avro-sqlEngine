package com.avrosql.validator.bound;

public record BoundOrderItem(BoundExpr expression, SortDirection direction) {
}
