package com.avrosql.lexer;

/**
 * Character classes shared by the Lexer and the readers.
 * ASCII only, matching Avro's name rule [A-Za-z_][A-Za-z0-9_]*.
 */
public final class Chars {

    public static final char NEWLINE = '\n';

    private Chars() {
    }

    public static boolean isWhitespace(char character) {
        return character == ' ' || character == '\t' || character == '\r' || character == NEWLINE;
    }

    public static boolean isLetter(char character) {
        return (character >= 'a' && character <= 'z') || (character >= 'A' && character <= 'Z') || character == '_';
    }

    public static boolean isDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
