package com.avrosql.server;

// The HTTP request itself is unusable (not the SQL inside it).
final class BadRequestException extends RuntimeException {

    BadRequestException(String message) {
        super(message);
    }
}
