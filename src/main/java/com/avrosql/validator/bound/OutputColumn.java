package com.avrosql.validator.bound;

// Type and nullability are the expression's. Names can repeat, so identify a column by its place in the list.
public record OutputColumn(String name, BoundExpr expression) {
}
