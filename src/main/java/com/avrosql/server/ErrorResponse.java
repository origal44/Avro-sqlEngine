package com.avrosql.server;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ErrorResponse(Body error) {

    // position is left out of the JSON when the error has none.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Body(String type, String message, Integer position) {
    }

    public static ErrorResponse of(String type, String message, Integer position) {
        return new ErrorResponse(new Body(type, message, position));
    }
}
