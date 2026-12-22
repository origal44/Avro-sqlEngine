package com.avrosql.catalog;

import com.avrosql.exception.ErrorCode;
import com.avrosql.validator.StubCatalog;
import org.apache.avro.Schema;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericDatumWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AvroCatalogTest {

    @TempDir
    Path folder;

    private Path write(String fileName, String schemaJson) throws IOException {
        Path file = folder.resolve(fileName);
        Schema schema = new Schema.Parser().parse(schemaJson);
        try (DataFileWriter<Object> writer = new DataFileWriter<>(new GenericDatumWriter<>(schema))) {
            writer.create(schema, file.toFile());
        }
        return file;
    }

    private static String record(String... fields) {
        return "{\"type\": \"record\", \"name\": \"Row\", \"fields\": [" + String.join(", ", fields) + "]}";
    }

    private static String field(String name, String type) {
        return "{\"name\": \"" + name + "\", \"type\": " + type + "}";
    }

    private void assertFails(ErrorCode code, String table) {
        CatalogException e = assertThrows(CatalogException.class, () -> new AvroCatalog(folder).getTable(table));
        assertEquals(code, e.code(), e.getMessage());
    }

    @Test
    void readsTheColumnsInOrder() throws IOException {
        Path file = write("people.avro", record(field("name", "\"string\""), field("age", "[\"null\", \"int\"]")));
        TableEntry entry = new AvroCatalog(folder).getTable("people");

        assertEquals(List.of(new Column("name", SqlType.STRING, false, 0), new Column("age", SqlType.INT, true, 1)),
                entry.schema().columns());
        assertEquals("Row", entry.avroSchema().getName());
        assertEquals(List.of(file), entry.files());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "\"boolean\"                                             | BOOLEAN     | false",
            "\"int\"                                                 | INT         | false",
            "\"long\"                                                | LONG        | false",
            "\"float\"                                               | FLOAT       | false",
            "\"double\"                                              | DOUBLE      | false",
            "\"string\"                                              | STRING      | false",
            "[\"null\", \"long\"]                                    | LONG        | true",
            "[\"string\", \"null\"]                                  | STRING      | true",
            "[\"int\"]                                               | INT         | false",
            "\"bytes\"                                               | UNSUPPORTED | false",
            "\"null\"                                                | UNSUPPORTED | true",
            "[\"int\", \"string\"]                                   | UNSUPPORTED | false",
            "[\"null\", \"int\", \"string\"]                         | UNSUPPORTED | true",
            "{\"type\": \"array\", \"items\": \"string\"}            | UNSUPPORTED | false",
            "[\"null\", {\"type\": \"map\", \"values\": \"int\"}]    | UNSUPPORTED | true",
            "{\"type\": \"enum\", \"name\": \"E\", \"symbols\": [\"A\"]} | UNSUPPORTED | false",
            "{\"type\": \"fixed\", \"name\": \"F\", \"size\": 4}     | UNSUPPORTED | false",
            "{\"type\": \"int\", \"logicalType\": \"date\"}          | UNSUPPORTED | false",
            "{\"type\": \"long\", \"logicalType\": \"timestamp-millis\"} | UNSUPPORTED | false",
            "{\"type\": \"string\", \"logicalType\": \"uuid\"}       | UNSUPPORTED | false"})
    void typeMapping(String avroType, SqlType type, boolean nullable) throws IOException {
        write("t.avro", record(field("c", avroType)));
        assertEquals(List.of(new Column("c", type, nullable, 0)),
                new AvroCatalog(folder).getTable("t").schema().columns());
    }

    @Test
    void tableNamesIgnoreCase() throws IOException {
        write("Users.avro", record(field("a", "\"int\"")));
        assertEquals(1, new AvroCatalog(folder).getTable("USERS").schema().columns().size());
        assertEquals(List.of("Users"), new AvroCatalog(folder).tableNames());
    }

    @Test
    void missingTable() throws IOException {
        Files.writeString(folder.resolve("notes.txt"), "not a table");
        assertFails(ErrorCode.TABLE_NOT_FOUND, "users");
        assertFails(ErrorCode.TABLE_NOT_FOUND, "notes");
    }

    @Test
    void fileThatIsNotAvro() throws IOException {
        Files.writeString(folder.resolve("fake.avro"), "just some text, not Avro");
        Files.createFile(folder.resolve("empty.avro"));
        assertFails(ErrorCode.TABLE_NOT_READABLE, "fake");
        assertFails(ErrorCode.TABLE_NOT_READABLE, "empty");
    }

    @Test
    void schemaThatIsNotATable() throws IOException {
        write("numbers.avro", "\"int\"");
        write("twins.avro", record(field("Name", "\"int\""), field("name", "\"int\"")));
        assertFails(ErrorCode.INVALID_TABLE_SCHEMA, "numbers");
        assertFails(ErrorCode.INVALID_TABLE_SCHEMA, "twins");
    }

    @Test
    void folderMustExist() {
        assertThrows(IllegalArgumentException.class, () -> new AvroCatalog(folder.resolve("nope")));
    }

    @Test
    void theExampleFileMatchesTheStub() {
        assertEquals(new StubCatalog().getTable("users").schema(),
                new AvroCatalog(Path.of("data")).getTable("users").schema());
    }
}
