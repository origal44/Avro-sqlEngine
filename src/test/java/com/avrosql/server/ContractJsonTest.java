package com.avrosql.server;

import com.avrosql.service.Column;
import com.avrosql.service.QueryResult;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ContractJsonTest {

    private static final List<Column> NAME = List.of(new Column("name", "STRING", true));

    private static String json(Object value) throws Exception {
        return Json.MAPPER.writeValueAsString(value);
    }

    @Test
    void resultMatchesContract() throws Exception {
        var result = new QueryResult(NAME, List.of(List.of("Ori"), Arrays.asList((Object) null)));
        assertEquals("{\"columns\":[{\"name\":\"name\",\"type\":\"STRING\",\"nullable\":true}],"
                + "\"rows\":[[\"Ori\"],[null]]}", json(result));
    }

    @Test
    void nullAndEmptyStringStayDifferent() throws Exception {
        var result = new QueryResult(NAME, List.of(Arrays.asList((Object) null), List.of("")));
        assertEquals("{\"columns\":[{\"name\":\"name\",\"type\":\"STRING\",\"nullable\":true}],"
                + "\"rows\":[[null],[\"\"]]}", json(result));
    }

    @Test
    void emptyResultKeepsColumns() throws Exception {
        var result = new QueryResult(NAME, List.of());
        assertEquals("{\"columns\":[{\"name\":\"name\",\"type\":\"STRING\",\"nullable\":true}],"
                + "\"rows\":[]}", json(result));
    }

    @Test
    void errorWithPosition() throws Exception {
        assertEquals("{\"error\":{\"type\":\"SyntaxError\",\"message\":\"bad\",\"position\":17}}",
                json(ErrorResponse.of("SyntaxError", "bad", 17)));
    }

    @Test
    void errorWithoutPositionOmitsTheField() throws Exception {
        assertEquals("{\"error\":{\"type\":\"BadRequest\",\"message\":\"bad\"}}",
                json(ErrorResponse.of("BadRequest", "bad", null)));
    }

    @Test
    void requestReadsSqlAndIgnoresUnknownFields() throws Exception {
        var request = Json.MAPPER.readValue("{\"sql\":\"SELECT a FROM t\",\"limit\":10}", QueryRequest.class);
        assertEquals("SELECT a FROM t", request.sql());
    }
}
