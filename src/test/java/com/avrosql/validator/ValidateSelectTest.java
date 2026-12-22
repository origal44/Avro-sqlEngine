package com.avrosql.validator;

import com.avrosql.catalog.CatalogException;
import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.BoundBinary;
import com.avrosql.validator.bound.BoundColumnRef;
import com.avrosql.validator.bound.BoundExpr;
import com.avrosql.validator.bound.BoundLiteral;
import com.avrosql.validator.bound.BoundSelect;
import com.avrosql.validator.bound.OutputColumn;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

import static com.avrosql.catalog.SqlType.*;
import static com.avrosql.exception.ErrorCode.*;
import static com.avrosql.validator.Validation.*;
import static org.junit.jupiter.api.Assertions.*;

class ValidateSelectTest {

    private static final BoundColumnRef NAME = new BoundColumnRef("name", 0, STRING, false);
    private static final BoundColumnRef AGE = new BoundColumnRef("age", 1, INT, false);
    private static final BoundColumnRef SALARY = new BoundColumnRef("salary", 2, DOUBLE, true);
    private static final BoundColumnRef CITY = new BoundColumnRef("city", 3, STRING, false);

    private static List<String> names(String sql) {
        return validate(sql).columns().stream().map(OutputColumn::name).toList();
    }

    @Test
    void columnsKeepTheOrderOfTheQueryAndTheIndexOfTheTable() {
        BoundSelect s = validate("SELECT salary, name FROM users;");
        assertEquals(List.of(new OutputColumn("salary", SALARY), new OutputColumn("name", NAME)), s.columns());
        assertFalse(s.grouped());
        assertFalse(s.distinct());
        assertEquals(new StubCatalog().getTable("users"), s.table());
    }

    @Test
    void namesIgnoreCase() {
        assertEquals(List.of(new OutputColumn("name", NAME)), validate("SELECT NAME FROM users;").columns());
    }

    @Test
    void selectAllSkipsUnsupportedColumns() {
        assertEquals(List.of(new OutputColumn("name", NAME), new OutputColumn("age", AGE),
                new OutputColumn("salary", SALARY), new OutputColumn("city", CITY)),
                validate("SELECT * FROM users;").columns());
    }

    @Test
    void aSkippedColumnDoesNotShiftTheIndexes() {
        assertEquals(List.of(new OutputColumn("id", new BoundColumnRef("id", 0, LONG, false)),
                new OutputColumn("score", new BoundColumnRef("score", 2, FLOAT, false)),
                new OutputColumn("active", new BoundColumnRef("active", 3, BOOLEAN, true))),
                validate("SELECT * FROM events;").columns());
    }

    @Test
    void columnErrors() {
        assertFails(UNKNOWN_COLUMN, "SELECT ^phone FROM users;");
        assertFails(UNKNOWN_COLUMN, "SELECT name,\n  ^phone FROM users;");
        assertFails(UNSUPPORTED_COLUMN_TYPE, "SELECT ^tags FROM users;");
        assertFails(UNSUPPORTED_COLUMN_TYPE, "SELECT COUNT(^tags) FROM users;");
        assertFails(UNSUPPORTED_COLUMN_TYPE, "SELECT name FROM users WHERE ^tags IS NULL;");
        assertFails(UNSUPPORTED_COLUMN_TYPE, "SELECT ^* FROM blobs;");
    }

    @Test
    void catalogErrorsPassThrough() {
        CatalogException e = assertThrows(CatalogException.class, () -> validate("SELECT name FROM customers;"));
        assertEquals(TABLE_NOT_FOUND, e.code());
        assertEquals(0, e.line());
    }

    @Test
    void expressionIsResolvedAllTheWayDown() {
        assertEquals(new BoundBinary(AGE, BinaryOperator.MULTIPLY, new BoundLiteral(2, INT, false), INT, false),
                output("SELECT age * 2 FROM users;", 0));
    }

    @Test
    void literalValueMatchesItsType() {
        assertEquals(new BoundLiteral(3000000000L, LONG, false), output("SELECT 3000000000 FROM users;", 0));
        assertEquals(new BoundLiteral(null, NULL, true), output("SELECT NULL FROM users;", 0));
    }

    @ParameterizedTest
    @CsvSource({
            "users, 7 / 2, INT, false", "users, age + 3000000000, LONG, false",
            "events, 3000000000 + score, DOUBLE, false", "events, -score, FLOAT, false",
            "events, id + NULL, LONG, true", "events, active, BOOLEAN, true", "events, NOT active, BOOLEAN, true",
            "events, active IS NULL, BOOLEAN, false", "events, active IS NOT NULL, BOOLEAN, false"})
    void typeAndNullability(String table, String expression, String type, boolean nullable) {
        BoundExpr bound = output("SELECT " + expression + " FROM " + table + ";", 0);
        assertEquals(type, bound.type().name());
        assertEquals(nullable, bound.nullable());
    }

    @Test
    void outputNames() {
        assertEquals(List.of("d", "age", "?column?", "avg", "count", "?column?"),
                names("SELECT MAX(age) AS d, age, age + 1, AVG(salary), COUNT(*), 5 FROM users GROUP BY age;"));
        assertEquals(List.of("name", "name"), names("SELECT name, name FROM users;"));
    }

    @Test
    void arithmeticOnAStringIsRejectedAtTheOperator() {
        assertFails(TYPE_MISMATCH, "SELECT name ^+ 5 FROM users;");
        assertFails(TYPE_MISMATCH, "SELECT ^-name FROM users;");
    }

    @Test
    void distinctLimitAndOffsetAreCopied() {
        BoundSelect s = validate("SELECT DISTINCT name FROM users LIMIT 5 OFFSET 2;");
        assertTrue(s.distinct());
        assertEquals(Optional.of(5L), s.limit());
        assertEquals(Optional.of(2L), s.offset());
        assertEquals(Optional.empty(), validate("SELECT name FROM users;").limit());
    }
}
