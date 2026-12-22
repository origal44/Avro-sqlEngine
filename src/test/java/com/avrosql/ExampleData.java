package com.avrosql;

import org.apache.avro.Schema;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.generic.GenericRecordBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

// Run main to write data/users.avro again.
public final class ExampleData {

    private static final Schema USERS = new Schema.Parser().parse("""
            {"type": "record", "name": "User", "fields": [
              {"name": "name",   "type": "string"},
              {"name": "age",    "type": "int"},
              {"name": "salary", "type": ["null", "double"], "default": null},
              {"name": "city",   "type": "string"},
              {"name": "tags",   "type": {"type": "array", "items": "string"}}
            ]}""");

    private ExampleData() {
    }

    public static void main(String[] args) throws IOException {
        Path file = Path.of("data", "users.avro");
        Files.createDirectories(file.getParent());
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>(USERS))) {
            writer.create(USERS, file.toFile());
            for (GenericRecord user : users()) {
                writer.append(user);
            }
        }
        System.out.println("Wrote " + file.toAbsolutePath());
    }

    private static List<GenericRecord> users() {
        return List.of(
                user("Dana", 31, 14500.0, "Haifa", "admin", "java"),
                user("Noam", 24, 9800.0, "Tel Aviv"),
                user("Maya", 45, 22000.0, "Haifa", "manager"),
                user("Eli", 19, null, "Jerusalem", "student"),
                user("Tamar", 38, 17250.5, "Tel Aviv", "java", "sql"),
                user("Yossi", 52, 19900.0, "Haifa"),
                user("Lior", 27, null, "Tel Aviv", "student", "sql"),
                user("Rina", 61, 12000.0, "Jerusalem"),
                user("Amit", 33, 15800.0, "Beer Sheva", "java"),
                user("Shira", 29, 13400.0, "Haifa", "sql"));
    }

    private static GenericRecord user(String name, int age, Double salary, String city, String... tags) {
        return new GenericRecordBuilder(USERS)
                .set("name", name)
                .set("age", age)
                .set("salary", salary)
                .set("city", city)
                .set("tags", List.of(tags))
                .build();
    }
}
