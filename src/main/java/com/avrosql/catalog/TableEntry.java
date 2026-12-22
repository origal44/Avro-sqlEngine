package com.avrosql.catalog;

import org.apache.avro.Schema;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

// schema is what queries see; avroSchema and files are what the Executor needs to read the rows.
public record TableEntry(TableSchema schema, Schema avroSchema, List<Path> files) {

    public TableEntry {
        Objects.requireNonNull(schema, "schema");
        Objects.requireNonNull(avroSchema, "avroSchema");
        files = List.copyOf(files);
    }
}
