package com.avrosql.server;

import com.avrosql.service.QueryService;
import com.avrosql.service.StubQueryService;
import com.fasterxml.jackson.databind.JsonNode;
import io.javalin.testtools.JavalinTest;
import okhttp3.Response;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueryEndpointTest {

    private record Reply(int status, String contentType, JsonNode body, String raw) {
    }

    private static Reply post(QueryService service, String body) {
        Reply[] reply = new Reply[1];
        JavalinTest.test(QueryServer.create(service), (server, client) -> {
            try (Response response = client.post("/query", body)) {
                String raw = response.body().string();
                reply[0] = new Reply(response.code(), response.header("Content-Type"), Json.MAPPER.readTree(raw), raw);
            }
        });
        return reply[0];
    }

    private static Reply post(String body) {
        return post(new StubQueryService(), body);
    }

    private static void assertError(Reply reply, int status, String type) {
        assertEquals(status, reply.status(), reply.raw());
        assertEquals(type, reply.body().path("error").path("type").asText(), reply.raw());
        assertFalse(reply.body().path("error").path("message").asText().isBlank());
    }

    @Test
    void validQueryReturns200WithColumnsAndRows() {
        Reply reply = post("{\"sql\": \"SELECT name FROM users;\"}");
        assertEquals(200, reply.status());
        assertTrue(reply.contentType().startsWith("application/json"));
        assertEquals("{\"columns\":[{\"name\":\"name\",\"type\":\"STRING\",\"nullable\":true}],"
                + "\"rows\":[[\"Ori\"],[null],[\"\"]]}", reply.raw());
    }

    @Test
    void lexicalErrorIs400WithPosition() {
        Reply reply = post("{\"sql\": \"SELECT 'oops FROM t\"}");
        assertError(reply, 400, "LexicalError");
        assertEquals(8, reply.body().path("error").path("position").asInt());
    }

    @Test
    void unexpectedCharacterIs400WithPosition() {
        Reply reply = post("{\"sql\": \"SELECT # FROM t\"}");
        assertError(reply, 400, "LexicalError");
        assertEquals(8, reply.body().path("error").path("position").asInt());
    }

    @Test
    void positionCountsEarlierLines() {
        Reply reply = post("{\"sql\": \"SELECT a\\nFROM 'oops\"}");
        assertError(reply, 400, "LexicalError");
        assertEquals(15, reply.body().path("error").path("position").asInt());
    }

    @Test
    void syntaxIsNotCheckedYet() {
        assertEquals(200, post("{\"sql\": \"SELECT name FROM;\"}").status());
    }

    @Test
    void brokenJsonIsBadRequest() {
        Reply reply = post("{\"sql\": ");
        assertError(reply, 400, "BadRequest");
        assertTrue(reply.body().path("error").path("position").isMissingNode());
    }

    @Test
    void missingSqlIsBadRequest() {
        assertError(post("{}"), 400, "BadRequest");
    }

    @Test
    void blankSqlIsBadRequest() {
        assertError(post("{\"sql\": \"   \"}"), 400, "BadRequest");
    }

    @Test
    void emptyBodyIsBadRequest() {
        assertError(post(""), 400, "BadRequest");
    }

    @Test
    void bodyThatIsNotAnObjectIsBadRequest() {
        assertError(post("[\"SELECT 1\"]"), 400, "BadRequest");
    }

    @Test
    void unexpectedErrorIs500WithoutDetails() {
        Reply reply = post(sql -> {
            throw new IllegalStateException("secret internal detail");
        }, "{\"sql\": \"SELECT name FROM users\"}");
        assertError(reply, 500, "InternalError");
        assertFalse(reply.raw().contains("secret"));
        assertFalse(reply.raw().contains("IllegalStateException"));
        assertTrue(reply.body().path("error").path("position").isMissingNode());
    }
}
