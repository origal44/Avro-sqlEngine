package com.avrosql.catalog;

import com.avrosql.exception.ErrorCode;
import org.apache.avro.AvroRuntimeException;
import org.apache.avro.Schema;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.generic.GenericDatumReader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

// A folder of Avro files: users.avro is the table "users".
public final class AvroCatalog implements Catalog {

    private static final String EXTENSION = ".avro";

    private final Path folder;

    public AvroCatalog(Path folder) {
        if (!Files.isDirectory(folder)) {
            throw new IllegalArgumentException("not a folder: " + folder.toAbsolutePath());
        }
        this.folder = folder;
    }

    @Override
    public TableEntry getTable(String name) {
        // listing the folder ignores case on every OS, and a name can't reach outside it
        Path file = tableFiles().stream()
                .filter(path -> tableName(path).equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new CatalogException(ErrorCode.TABLE_NOT_FOUND,
                        "Table '%s' not found".formatted(name)));
        Schema schema = readSchema(name, file);
        return new TableEntry(toTableSchema(name, schema), schema, List.of(file));
    }

    public List<String> tableNames() {
        return tableFiles().stream().map(AvroCatalog::tableName).toList();
    }

    private List<Path> tableFiles() {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(EXTENSION))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String tableName(Path file) {
        String fileName = file.getFileName().toString();
        return fileName.substring(0, fileName.length() - EXTENSION.length());
    }

    // reads only the file's header, not its rows
    private static Schema readSchema(String table, Path file) {
        try (DataFileReader<Object> reader = new DataFileReader<>(file.toFile(), new GenericDatumReader<>())) {
            return reader.getSchema();
        } catch (IOException | AvroRuntimeException e) {
            throw new CatalogException(ErrorCode.TABLE_NOT_READABLE,
                    "Table '%s' is not a readable Avro file".formatted(table));
        }
    }

    private static TableSchema toTableSchema(String table, Schema schema) {
        if (schema.getType() != Schema.Type.RECORD) {
            throw new CatalogException(ErrorCode.INVALID_TABLE_SCHEMA,
                    "Table '%s' has no columns: its Avro schema is not a record".formatted(table));
        }
        try {
            return new TableSchema(schema.getFields().stream().map(AvroCatalog::toColumn).toList());
        } catch (IllegalArgumentException e) {
            throw new CatalogException(ErrorCode.INVALID_TABLE_SCHEMA,
                    "Table '%s' can't be used: %s".formatted(table, e.getMessage()));
        }
    }

    private static Column toColumn(Schema.Field field) {
        Schema schema = field.schema();
        return new Column(field.name(), toSqlType(schema), schema.isNullable(), field.pos());
    }

    private static SqlType toSqlType(Schema schema) {
        // a date is stored as an int, but comparing it as a number would be wrong
        if (schema.getLogicalType() != null) {
            return SqlType.UNSUPPORTED;
        }
        return switch (schema.getType()) {
            case BOOLEAN -> SqlType.BOOLEAN;
            case INT -> SqlType.INT;
            case LONG -> SqlType.LONG;
            case FLOAT -> SqlType.FLOAT;
            case DOUBLE -> SqlType.DOUBLE;
            case STRING -> SqlType.STRING;
            case UNION -> unionType(schema);
            case RECORD, ENUM, ARRAY, MAP, FIXED, BYTES, NULL -> SqlType.UNSUPPORTED;
        };
    }

    // ["null", T] is a nullable T; a union of several real types has no single SQL type
    private static SqlType unionType(Schema union) {
        List<Schema> types = union.getTypes().stream().filter(type -> type.getType() != Schema.Type.NULL).toList();
        return types.size() == 1 ? toSqlType(types.getFirst()) : SqlType.UNSUPPORTED;
    }
}
