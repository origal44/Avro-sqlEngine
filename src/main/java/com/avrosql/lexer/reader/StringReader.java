package com.avrosql.lexer.reader;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.token.TokenType;

/**
 * Reads single-quoted string literals. Inside a string nothing is classified:
 * only a closing quote ends it, and '' stands for one quote character.
 * The token text is the raw source, quotes and escapes included (e.g. 'it''s').
 */
public final class StringReader extends TokenReader {

    private static final char QUOTE = '\'';
    private static final String UNTERMINATED = "Unterminated string";

    @Override
    public boolean isToken(char character) {
        return character == QUOTE;
    }

    @Override
    protected TokenType scan(TokenBuilder token) {
        token.take(); // opening quote

        while (!token.isAtEnd()) {
            if (token.take() == QUOTE) {
                if (token.peek() != QUOTE) {
                    return TokenType.STRING; // closing quote
                }
                token.take(); // '' is an escaped quote, keep reading
            }
        }
        throw token.errorAtStart(ErrorCode.UNTERMINATED_STRING, UNTERMINATED, QUOTE);
    }
}
