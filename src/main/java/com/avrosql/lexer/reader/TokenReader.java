package com.avrosql.lexer.reader;

import com.avrosql.lexer.Cursor;
import com.avrosql.lexer.token.Token;
import com.avrosql.lexer.token.TokenType;

public abstract class TokenReader {

    public abstract boolean isToken(char character);

    public final Token read(Cursor cursor) {
        TokenBuilder token = new TokenBuilder(cursor);
        TokenType type = scan(token);
        return token.build(type);
    }

    protected abstract TokenType scan(TokenBuilder token);
}
