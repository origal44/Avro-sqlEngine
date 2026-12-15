package com.avrosql.server;

import com.avrosql.lexer.LexicalError;
import com.avrosql.lexer.exception.LexicalRuntimeException;
import com.avrosql.service.QueryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.json.JavalinJackson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public final class QueryServer {

    private static final Logger LOG = LoggerFactory.getLogger(QueryServer.class);
    private static final String SQL_ATTRIBUTE = "sql";
    private static final String BAD_JSON = "Request body must be a JSON object like {\"sql\": \"SELECT ...\"}";
    private static final String MISSING_SQL = "Field \"sql\" is required and must not be empty";

    private QueryServer() {
    }

    // Builds the app without starting it, so tests can run it on a random port.
    public static Javalin create(QueryService service) {
        Javalin app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(Json.MAPPER, false));
            config.requestLogger.http((ctx, ms) ->
                    LOG.info("{} {} -> {} ({} ms)", ctx.method(), ctx.path(), ctx.statusCode(), Math.round(ms)));
        });

        app.get("/health", ctx -> ctx.json(Map.of("status", "ok")));
        app.post("/query", ctx -> {
            String sql = readSql(ctx.body());
            ctx.attribute(SQL_ATTRIBUTE, sql);
            ctx.json(service.execute(sql));
        });

        app.exception(LexicalRuntimeException.class, (e, ctx) -> queryError(ctx, "LexicalError", e.getMessage(), e));
        app.exception(BadRequestException.class, (e, ctx) ->
                ctx.status(400).json(ErrorResponse.of("BadRequest", e.getMessage(), null)));
        app.exception(Exception.class, (e, ctx) -> {
            LOG.error("Unexpected error for {} {}", ctx.method(), ctx.path(), e);
            ctx.status(500).json(ErrorResponse.of("InternalError", "Internal server error", null));
        });
        return app;
    }

    private static String readSql(String body) {
        QueryRequest request;
        try {
            request = Json.MAPPER.readValue(body, QueryRequest.class);
        } catch (JsonProcessingException e) {
            throw new BadRequestException(BAD_JSON);
        }
        if (request == null || request.sql() == null || request.sql().isBlank()) {
            throw new BadRequestException(MISSING_SQL);
        }
        return request.sql();
    }

    private static void queryError(Context ctx, String type, String message, LexicalError where) {
        String sql = ctx.attribute(SQL_ATTRIBUTE);
        ctx.status(400).json(ErrorResponse.of(type, message, ErrorPositions.offset(sql, where.line(), where.column())));
    }
}
