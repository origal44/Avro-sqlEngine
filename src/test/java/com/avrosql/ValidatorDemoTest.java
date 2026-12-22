package com.avrosql;

import com.avrosql.catalog.AvroCatalog;
import com.avrosql.cli.Terminal;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// Runs on the real data/users.avro.
class ValidatorDemoTest {

    private static final String NL = System.lineSeparator();

    private final ValidatorDemo demo = new ValidatorDemo(new AvroCatalog(Path.of("data")));

    @Test
    void printsTheBoundTree() {
        assertEquals(String.join(NL,
                "BoundSelect",
                "  WHERE",
                "    GREATER : BOOLEAN",
                "      Column age #1 : INT",
                "      Literal 25 : INT",
                "  GROUP BY",
                "    Column city #3 : STRING",
                "  HAVING",
                "    GREATER : BOOLEAN",
                "      COUNT(*) : LONG",
                "      Literal 2 : INT",
                "  SELECT",
                "    city =",
                "      GroupKey 0 : STRING",
                "    avg_pay =",
                "      AVG : DOUBLE?",
                "        Column salary #2 : DOUBLE?",
                "  ORDER BY",
                "    DESC",
                "      AVG : DOUBLE?",
                "        Column salary #2 : DOUBLE?",
                "  LIMIT 5",
                ""), demo.describe("SELECT city, AVG(salary) AS avg_pay FROM users WHERE age > 25 GROUP BY city "
                + "HAVING COUNT(*) > 2 ORDER BY avg_pay DESC LIMIT 5;"));
    }

    @Test
    void pointsAtTheError() {
        String output = demo.describe("SELECT phone FROM users;");
        assertTrue(output.startsWith("  SELECT phone FROM users;" + NL + "         ^" + NL + "  UNKNOWN_COLUMN: "),
                output);
    }

    @Test
    void anErrorWithoutAPositionHasNoMarker() {
        assertEquals("  TABLE_NOT_FOUND: Table 'nope' not found", demo.describe("SELECT a FROM nope;"));
    }

    @Test
    void listsTheTablesAndExits() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        demo.run(new Terminal(new ByteArrayInputStream("\n".getBytes(StandardCharsets.UTF_8)),
                new PrintStream(out, true, StandardCharsets.UTF_8)));
        String output = out.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("users(name STRING, age INT, salary DOUBLE?, city STRING, tags UNSUPPORTED)"), output);
        assertTrue(output.endsWith("Goodbye." + NL), output);
    }
}
