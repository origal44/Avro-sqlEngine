package com.avrosql.lexer.reader;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.Cursor;
import com.avrosql.lexer.exception.LexicalException;
import com.avrosql.lexer.token.Token;
import com.avrosql.lexer.token.TokenType;

public final class TokenBuilder {

    @FunctionalInterface
    public interface CharTest {
        boolean test(char character);
    }

    private final Cursor cursor;
    private final int line;
    private final int column;
    private final StringBuilder text = new StringBuilder();

    TokenBuilder(Cursor cursor) {
        this.cursor = cursor;
        this.line = cursor.line();
        this.column = cursor.column();
    }

    public char peek() {
        return cursor.peek();
    }

    public char peekNext() {
        return cursor.peekNext();
    }

    public boolean isAtEnd() {
        return cursor.isAtEnd();
    }

    public char take() {
        char character = cursor.advance();
        text.append(character);
        return character;
    }

    public void takeWhile(CharTest test) {
        while (test.test(cursor.peek())) {
            take();
        }
    }

    public String text() {
        return text.toString();
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    public LexicalException errorAtStart(char character) {
        return new LexicalException(character, line, column);
    }

    public LexicalException errorAtStart(ErrorCode code, String problem, char character) {
        return new LexicalException(code, problem, character, line, column);
    }

    // the next character to be read, not the token start
    public LexicalException errorAtCursor(char character) {
        return new LexicalException(character, cursor.line(), cursor.column());
    }

    Token build(TokenType type) {
        return new Token(type, text.toString(), line, column);
    }
}
