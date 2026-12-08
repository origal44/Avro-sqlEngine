package com.avrosql.lexer.exception;

import com.avrosql.exception.ErrorCode;
import com.avrosql.exception.QueryException;
import com.avrosql.lexer.LexicalError;

/**
 * Thrown by {@link com.avrosql.lexer.Lexer#tokenize()} when the input cannot be turned into tokens.
 * Checked, so every caller of the Lexer has to decide what to do with bad input.
 * Carries the character at the reported position and its line and column.
 */
public final class LexicalException extends QueryException implements LexicalError {

    private static final String UNEXPECTED_CHARACTER = "Unexpected character '%c'";

    private final char character;

    /** A character that cannot start any token. */
    public LexicalException(char character, int line, int column) {
        this(ErrorCode.UNEXPECTED_CHARACTER, UNEXPECTED_CHARACTER.formatted(character), character, line, column);
    }

    /** Any other lexical error, with its own code and problem text (e.g. an unterminated string). */
    public LexicalException(ErrorCode code, String problem, char character, int line, int column) {
        super(code, problem, line, column);
        this.character = character;
    }

    @Override
    public char character() {
        return character;
    }
}
