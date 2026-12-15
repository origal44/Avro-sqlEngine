package com.avrosql.server;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServerConfigTest {

    @Test
    void defaultPortWhenUnset() {
        assertEquals(ServerConfig.DEFAULT_PORT, ServerConfig.fromEnv(Map.of()).port());
    }

    @Test
    void portFromEnvironment() {
        assertEquals(8080, ServerConfig.fromEnv(Map.of("PORT", "8080")).port());
    }

    @Test
    void blankPortUsesDefault() {
        assertEquals(ServerConfig.DEFAULT_PORT, ServerConfig.fromEnv(Map.of("PORT", " ")).port());
    }

    @Test
    void nonNumericPortIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ServerConfig.fromEnv(Map.of("PORT", "abc")));
    }

    @Test
    void outOfRangePortIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ServerConfig.fromEnv(Map.of("PORT", "0")));
        assertThrows(IllegalArgumentException.class, () -> ServerConfig.fromEnv(Map.of("PORT", "70000")));
    }
}
