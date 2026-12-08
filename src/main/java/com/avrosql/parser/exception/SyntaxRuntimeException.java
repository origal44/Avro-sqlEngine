package com.avrosql.parser.exception;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.token.Token;

// Thrown inside the parser; Parser.parse() unwraps it.
public final class SyntaxRuntimeException extends RuntimeException {

    public SyntaxRuntimeException(SyntaxException cause) {
        super(cause.getMessage(), cause);
    }

    public static SyntaxRuntimeException of(ErrorCode code, String problem, Token token) {
        return new SyntaxRuntimeException(new SyntaxException(code, problem, token));
    }

    @Override
    public synchronized SyntaxException getCause() {
        return (SyntaxException) super.getCause();
    }
}
