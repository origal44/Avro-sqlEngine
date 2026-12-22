package com.avrosql.validator;

import com.avrosql.validator.bound.AggregateFunction;
import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.BoundAggregate;
import com.avrosql.validator.bound.BoundBinary;
import com.avrosql.validator.bound.BoundColumnRef;
import com.avrosql.validator.bound.BoundGroupKey;
import com.avrosql.validator.bound.BoundLiteral;
import com.avrosql.validator.bound.BoundOrderItem;
import com.avrosql.validator.bound.BoundSelect;
import com.avrosql.validator.bound.OutputColumn;
import com.avrosql.validator.bound.SortDirection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static com.avrosql.catalog.SqlType.*;
import static com.avrosql.exception.ErrorCode.*;
import static com.avrosql.validator.Validation.*;
import static org.junit.jupiter.api.Assertions.*;

class ValidateGroupByTest {

    private static final BoundColumnRef AGE = new BoundColumnRef("age", 1, INT, false);
    private static final BoundColumnRef SALARY = new BoundColumnRef("salary", 2, DOUBLE, true);
    private static final BoundColumnRef CITY = new BoundColumnRef("city", 3, STRING, false);
    private static final BoundGroupKey CITY_KEY = new BoundGroupKey(0, STRING, false);
    private static final BoundAggregate COUNT_ALL =
            new BoundAggregate(AggregateFunction.COUNT, Optional.empty(), LONG, false);
    private static final BoundAggregate AVG_SALARY =
            new BoundAggregate(AggregateFunction.AVG, Optional.of(SALARY), DOUBLE, true);

    private static BoundLiteral num(int value) {
        return new BoundLiteral(value, INT, false);
    }

    @Test
    void wholeQuery() {
        BoundSelect expected = new BoundSelect(new StubCatalog().getTable("users"), false,
                Optional.of(new BoundBinary(AGE, BinaryOperator.GREATER, num(25), BOOLEAN, false)),
                true, List.of(CITY),
                Optional.of(new BoundBinary(COUNT_ALL, BinaryOperator.GREATER, num(2), BOOLEAN, false)),
                List.of(new OutputColumn("city", CITY_KEY), new OutputColumn("avg_pay", AVG_SALARY)),
                List.of(new BoundOrderItem(AVG_SALARY, SortDirection.DESC)), List.of(),
                Optional.of(5L), Optional.empty());

        assertEquals(expected, validate("SELECT city, AVG(salary) AS avg_pay FROM users WHERE age > 25 "
                + "GROUP BY city HAVING COUNT(*) > 2 ORDER BY avg_pay DESC LIMIT 5;"));
    }

    @Test
    void withoutGroupByTheWholeTableIsOneGroup() {
        BoundSelect s = validate("SELECT COUNT(*) FROM users HAVING COUNT(*) > 5;");
        assertTrue(s.grouped());
        assertTrue(s.groupBy().isEmpty());
        assertEquals(COUNT_ALL, s.columns().getFirst().expression());
    }

    @Test
    void aggregateTypes() {
        BoundSelect s = validate("SELECT SUM(age), MIN(name), COUNT(salary), MAX(age) + 1 FROM users;");
        assertEquals(List.of(LONG, STRING, LONG, INT), s.columns().stream().map(c -> c.expression().type()).toList());
        assertEquals(List.of(true, true, false, true),
                s.columns().stream().map(c -> c.expression().nullable()).toList());
    }

    @Test
    void anExpressionCanBeAKey() {
        assertEquals(new BoundGroupKey(1, INT, false),
                output("SELECT AGE  *  2 FROM users GROUP BY city, age * 2;", 0));
        assertEquals(new BoundBinary(new BoundGroupKey(0, INT, false), BinaryOperator.ADD, num(1), INT, false),
                output("SELECT age * 2 + 1 FROM users GROUP BY age * 2;", 0));
        assertFails(NOT_GROUPED, "SELECT ^age * 3 FROM users GROUP BY age * 2;");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT ^name, COUNT(*) FROM users;",
            "SELECT city, ^name FROM users GROUP BY city;",
            "SELECT city FROM users GROUP BY city HAVING ^age > 30;",
            "SELECT city FROM users GROUP BY city ORDER BY ^age;",
            "SELECT ^name FROM users ORDER BY COUNT(*);",
            "SELECT ^name FROM users HAVING TRUE;",
            "SELECT ^* FROM users GROUP BY city;",
            "SELECT COUNT(*) + ^age FROM users;"})
    void columnOutsideTheKeysIsNotGrouped(String sql) {
        assertFails(NOT_GROUPED, sql);
    }

    @Test
    void unknownAndUnsupportedColumnsAreNotReportedAsUngrouped() {
        assertFails(UNKNOWN_COLUMN, "SELECT ^phone, COUNT(*) FROM users;");
        assertFails(UNSUPPORTED_COLUMN_TYPE, "SELECT ^tags, COUNT(*) FROM users;");
    }

    @Test
    void selectAllIsValidWhenEveryColumnIsAKey() {
        assertEquals(4, validate("SELECT * FROM users GROUP BY city, salary, age, name;").columns().size());
    }

    @Test
    void anyColumnIsVisibleInsideAnAggregate() {
        BoundSelect s = validate("SELECT city FROM users GROUP BY city ORDER BY AVG(salary);");
        assertEquals(List.of(AVG_SALARY), s.hiddenSortColumns());
    }

    @Test
    void aliasesAreNotVisibleInsideAnAggregate() {
        BoundSelect s = validate("SELECT MAX(age) AS salary FROM users ORDER BY AVG(salary);");
        assertEquals(AVG_SALARY, s.orderBy().getFirst().expression());
        assertFails(UNKNOWN_COLUMN, "SELECT MAX(age) AS top FROM users ORDER BY SUM(^top);");
    }

    @Test
    void anAliasInsideAnExpressionWinsOverAKey() {
        BoundSelect s = validate("SELECT COUNT(*) AS age FROM users GROUP BY age * 2 ORDER BY age * 2;");
        assertEquals(new BoundBinary(COUNT_ALL, BinaryOperator.MULTIPLY, num(2), LONG, false),
                s.orderBy().getFirst().expression());
    }

    @Test
    void aliasesAreNotVisibleInGroupByAndHaving() {
        assertFails(UNKNOWN_COLUMN, "SELECT age * 2 AS d FROM users GROUP BY ^d;");
        assertFails(UNKNOWN_COLUMN, "SELECT SUM(salary) AS pay FROM users HAVING ^pay > 100;");
    }

    @Test
    void misplacedAggregates() {
        assertFails(AGGREGATE_IN_GROUP_BY, "SELECT city FROM users GROUP BY city, ^COUNT(*);");
        assertFails(NESTED_AGGREGATE, "SELECT COUNT(^SUM(age)) FROM users;");
        assertFails(NESTED_AGGREGATE, "SELECT COUNT(1 + ^SUM(age)) FROM users;");
    }

    @Test
    void typeErrors() {
        assertFails(TYPE_MISMATCH, "SELECT ^SUM(city) FROM users;");
        assertFails(TYPE_MISMATCH, "SELECT ^AVG(name) FROM users;");
        assertFails(TYPE_MISMATCH, "SELECT city FROM users GROUP BY city HAVING ^COUNT(*);");
    }

    @Test
    void distinctOnGroups() {
        assertFails(ORDER_BY_NOT_IN_SELECT, "SELECT DISTINCT city FROM users GROUP BY city ORDER BY ^COUNT(*);");
        assertTrue(validate("SELECT DISTINCT city FROM users GROUP BY city ORDER BY city;")
                .hiddenSortColumns().isEmpty());
    }
}
