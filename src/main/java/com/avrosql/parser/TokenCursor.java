package com.avrosql.parser;

import com.avrosql.lexer.token.Token;
import com.avrosql.lexer.token.TokenType;
import com.avrosql.parser.exception.SyntaxException;
import com.avrosql.parser.exception.SyntaxRuntimeException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

// Reads the token list left to right; the only class that moves through it.
final class TokenCursor {

    private final List<Token> tokens;
    private int current = 0;

    TokenCursor(List<Token> tokens) {
        if (tokens.isEmpty() || tokens.getLast().type() != TokenType.EOF) {
            throw new IllegalArgumentException("token list must end with EOF");
        }
        this.tokens = List.copyOf(tokens);
    }

    Token peek() {
        return tokens.get(current);
    }

    // stays on EOF, so peek() always has a token
    Token advance() {
        Token token = peek();
        if (token.type() != TokenType.EOF) {
            current++;
        }
        return token;
    }

    boolean check(TokenType type) {
        return peek().type() == type;
    }

    boolean match(TokenType type) {
        if (!check(type)) {
            return false;
        }
        advance();
        return true;
    }

    Token expect(TokenType type) {
        if (!check(type)) {
            throw new SyntaxRuntimeException(new SyntaxException(type, peek()));
        }
        return advance();
    }

    // item (',' item)*: no comma means the list is over
    <T> List<T> commaSeparated(Supplier<T> parseItem) {
        List<T> items = new ArrayList<>();
        do {
            items.add(parseItem.get());
        } while (match(TokenType.COMMA));
        return items;
    }
}
