package com.avrosql.exception;

import java.util.Objects;

// Every error caused by the user's query; the REST layer maps all of them to HTTP 400.
// getMessage() is "<problem> at line L, column C", or just "<problem>" when the position is unknown (line 0).
// Unchecked so the recursive-descent parser can throw it from anywhere, lambdas included.
public abstract class QueryException extends RuntimeException {

    private static final String AT_POSITION = "%s at line %d, column %d";

    private final ErrorCode code;
    private final String problem;
    private final int line;
    private final int column;

    protected QueryException(ErrorCode code, String problem, int line, int column) {
        super(message(problem, line, column));
        this.code = Objects.requireNonNull(code, "code");
        this.problem = Objects.requireNonNull(problem, "problem");
        this.line = line;
        this.column = column;
    }

    private static String message(String problem, int line, int column) {
        return line < 1 ? problem : AT_POSITION.formatted(problem, line, column);
    }

    public ErrorCode code() {
        return code;
    }

    public String problem() {
        return problem;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
