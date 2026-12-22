package com.avrosql.parser.ast;

// A node built with values the parser never produces: a bug in our code, not in the user's query.
public final class InvalidAstException extends RuntimeException {

    public InvalidAstException(String message) {
        super(message);
    }
}
