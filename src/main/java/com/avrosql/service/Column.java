package com.avrosql.service;

import java.util.Objects;

public record Column(String name, String type, boolean nullable) {

    public Column {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
    }
}
