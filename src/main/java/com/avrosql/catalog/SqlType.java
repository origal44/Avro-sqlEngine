package com.avrosql.catalog;

// NULL is only the type of the NULL literal; UNSUPPORTED is only the type of a column, never of an expression.
public enum SqlType { BOOLEAN, INT, LONG, FLOAT, DOUBLE, STRING, NULL, UNSUPPORTED }
