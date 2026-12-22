package com.avrosql.lexer;

import com.avrosql.lexer.exception.LexicalException;
import com.avrosql.lexer.reader.IdentifierReader;
import com.avrosql.lexer.reader.NumberReader;
import com.avrosql.lexer.reader.OperatorReader;
import com.avrosql.lexer.reader.StringReader;
import com.avrosql.lexer.reader.TokenReader;
import com.avrosql.lexer.token.Token;
import com.avrosql.lexer.token.TokenType;

import java.util.ArrayList;
import java.util.List;

public final class Lexer {

    private static final String EOF_TEXT = "";

    private final Cursor cursor;
    private final List<TokenReader> readers;

    public Lexer(String source) {
        this(source, defaultReaders());
    }

    // package-private so tests can plug in their own readers
    Lexer(String source, List<TokenReader> readers) {
        this.cursor = new Cursor(source);
        this.readers = List.copyOf(readers);
    }

    private static List<TokenReader> defaultReaders() {
        return List.of(
                new OperatorReader(),
                new NumberReader(),
                new StringReader(),
                new IdentifierReader());
    }

    public List<Token> tokenize() throws LexicalException {
        List<Token> tokens = new ArrayList<>();
        while (!cursor.isAtEnd()) {
            char current = cursor.peek();
            if (Chars.isWhitespace(current)) {
                cursor.advance(); // must consume, or the loop never ends
            } else {
                tokens.add(scanToken(current));
            }
        }
        tokens.add(new Token(TokenType.EOF, EOF_TEXT, cursor.line(), cursor.column()));
        return List.copyOf(tokens);
    }

    private Token scanToken(char firstChar) throws LexicalException {
        for (TokenReader reader : readers) {
            if (reader.isToken(firstChar)) {
                return reader.read(cursor);
            }
        }
        throw new LexicalException(firstChar, cursor.line(), cursor.column());
    }
}
