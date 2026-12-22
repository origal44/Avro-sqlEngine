package com.avrosql.validator;

import com.avrosql.catalog.Catalog;
import com.avrosql.catalog.CatalogException;
import com.avrosql.catalog.Column;
import com.avrosql.catalog.SqlType;
import com.avrosql.catalog.TableEntry;
import com.avrosql.catalog.TableSchema;
import com.avrosql.exception.ErrorCode;
import org.apache.avro.Schema;

import java.util.List;
import java.util.Map;

public final class StubCatalog implements Catalog {

    private static final Schema NO_AVRO_SCHEMA = Schema.create(Schema.Type.NULL);

    private static final Map<String, TableEntry> TABLES = Map.of(
            "users", table(
                    new Column("name", SqlType.STRING, false, 0),
                    new Column("age", SqlType.INT, false, 1),
                    new Column("salary", SqlType.DOUBLE, true, 2),
                    new Column("city", SqlType.STRING, false, 3),
                    new Column("tags", SqlType.UNSUPPORTED, false, 4)),
            // the unsupported column is in the middle, so skipping it could shift the indexes
            "events", table(
                    new Column("id", SqlType.LONG, false, 0),
                    new Column("payload", SqlType.UNSUPPORTED, false, 1),
                    new Column("score", SqlType.FLOAT, false, 2),
                    new Column("active", SqlType.BOOLEAN, true, 3)),
            "blobs", table(new Column("data", SqlType.UNSUPPORTED, false, 0)));

    private static TableEntry table(Column... columns) {
        return new TableEntry(new TableSchema(List.of(columns)), NO_AVRO_SCHEMA, List.of());
    }

    @Override
    public TableEntry getTable(String name) {
        TableEntry entry = TABLES.get(name);
        if (entry == null) {
            throw new CatalogException(ErrorCode.TABLE_NOT_FOUND, "Table '%s' not found".formatted(name));
        }
        return entry;
    }
}
