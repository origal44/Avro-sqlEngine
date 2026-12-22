package com.avrosql.parser;

import com.avrosql.lexer.token.Token;

// weakest first: each level binds tighter than the ones before it
enum Precedence {
    NONE, OR, AND, NOT, COMPARISON, SUM, PRODUCT, UNARY_MINUS;

    boolean tighterThan(Precedence other) {
        return compareTo(other) > 0;
    }

    // as an infix operator; tokens that aren't one get NONE, so the expression loop stops at them
    static Precedence of(Token token) {
        return switch (token.type()) {
            case STAR, SLASH, PERCENT -> PRODUCT;
            case PLUS, MINUS -> SUM;
            case EQUAL, NOT_EQUAL, LESS, LESS_EQUAL, GREATER, GREATER_EQUAL, IS, BETWEEN, IN, NOT, LIKE -> COMPARISON;
            case AND -> AND;
            case OR -> OR;
            default -> NONE;
        };
    }
}
