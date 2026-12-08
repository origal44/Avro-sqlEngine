package com.avrosql.lexer.reader;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.token.TokenType;

public final class StringReader extends TokenReader {

    private static final char QUOTE = '\'';
    private static final String UNTERMINATED = "Unterminated string";

    @Override
    public boolean isToken(char c) {
        return c == QUOTE;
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
        throw token.error(ErrorCode.UNTERMINATED_STRING, UNTERMINATED, QUOTE);
    }
}
