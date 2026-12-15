package com.avrosql.server;

// Turns the lexer's line and column into the contract's single 1-based character offset.
final class ErrorPositions {

    private ErrorPositions() {
    }

    // Lines split on '\n' only, matching the lexer's Cursor, so '\r' counts as a character.
    static Integer offset(String sql, int line, int column) {
        if (sql == null || line < 1 || column < 1) {
            return null;
        }
        int lineStart = 0;
        for (int l = 1; l < line; l++) {
            int newline = sql.indexOf('\n', lineStart);
            if (newline < 0) {
                return null;
            }
            lineStart = newline + 1;
        }
        return lineStart + column;
    }
}
