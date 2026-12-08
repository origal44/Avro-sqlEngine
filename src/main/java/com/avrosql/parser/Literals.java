package com.avrosql.parser;

import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.token.Token;
import com.avrosql.parser.exception.SyntaxException;
import com.avrosql.parser.exception.SyntaxRuntimeException;

// Turns NUMBER and STRING token text into Java values.
final class Literals {

    private static final String NUMBER_TOO_LARGE = "Number too large: '%s'";
    private static final String EXPECTED_INTEGER = "Expected a whole number but found %s";

    private Literals() {
    }

    // Long for a whole number, Double for a decimal
    // not a ?: — it would promote the long to double, turning 30 into 30.0
    static Number number(Token token) {
        if (isDecimal(token)) {
            return toDouble(token);
        }
        return toLong(token);
    }

    // for LIMIT and OFFSET
    static long wholeNumber(Token token) {
        if (isDecimal(token)) {
            throw SyntaxRuntimeException.of(ErrorCode.EXPECTED_INTEGER,
                    EXPECTED_INTEGER.formatted(SyntaxException.describe(token)), token);
        }
        return toLong(token);
    }

    // 'it''s' -> it's
    static String unquote(Token token) {
        String text = token.text();
        return text.substring(1, text.length() - 1).replace("''", "'");
    }

    private static boolean isDecimal(Token token) {
        return token.text().indexOf('.') >= 0;
    }

    private static long toLong(Token token) {
        try {
            return Long.parseLong(token.text());
        } catch (NumberFormatException e) {
            throw numberTooLarge(token);
        }
    }

    private static double toDouble(Token token) {
        double value = Double.parseDouble(token.text());
        if (Double.isInfinite(value)) {
            throw numberTooLarge(token);
        }
        return value;
    }

    private static SyntaxRuntimeException numberTooLarge(Token token) {
        return SyntaxRuntimeException.of(ErrorCode.NUMBER_TOO_LARGE, NUMBER_TOO_LARGE.formatted(token.text()), token);
    }
}
