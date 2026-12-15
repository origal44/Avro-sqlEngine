package com.avrosql.server;

import com.avrosql.service.StubQueryService;
import io.javalin.testtools.JavalinTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealthEndpointTest {

    @Test
    void healthReturnsOk() {
        JavalinTest.test(QueryServer.create(new StubQueryService()), (server, client) -> {
            var response = client.get("/health");
            assertEquals(200, response.code());
            assertEquals("{\"status\":\"ok\"}", response.body().string());
        });
    }

    @Test
    void unknownPathReturns404() {
        JavalinTest.test(QueryServer.create(new StubQueryService()), (server, client) ->
                assertEquals(404, client.get("/nope").code()));
    }
}
