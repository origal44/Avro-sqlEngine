package com.avrosql.server;

import java.util.Map;

public record ServerConfig(int port) {

    public static final int DEFAULT_PORT = 7070;

    public ServerConfig {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("PORT must be between 1 and 65535, got " + port);
        }
    }

    // Takes the environment as a map so tests don't depend on the real one.
    public static ServerConfig fromEnv(Map<String, String> env) {
        String port = env.get("PORT");
        if (port == null || port.isBlank()) {
            return new ServerConfig(DEFAULT_PORT);
        }
        try {
            return new ServerConfig(Integer.parseInt(port.trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("PORT must be a number, got \"" + port + "\"");
        }
    }
}
