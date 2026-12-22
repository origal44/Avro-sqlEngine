package com.avrosql.validator;

import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.BoundBetween;
import com.avrosql.validator.bound.BoundBinary;
import com.avrosql.validator.bound.BoundColumnRef;
import com.avrosql.validator.bound.BoundExpr;
import com.avrosql.validator.bound.BoundIn;
import com.avrosql.validator.bound.BoundLiteral;
import com.avrosql.validator.bound.BoundUnary;
import com.avrosql.validator.bound.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static com.avrosql.catalog.SqlType.*;
import static com.avrosql.exception.ErrorCode.*;
import static com.avrosql.validator.Validation.*;
import static org.junit.jupiter.api.Assertions.*;

class ValidateWhereTest {

    private static final BoundColumnRef AGE = new BoundColumnRef("age", 1, INT, false);

    private static BoundLiteral num(int value) {
        return new BoundLiteral(value, INT, false);
    }

    @Test
    void conditionIsBound() {
        assertEquals(new BoundBinary(AGE, BinaryOperator.GREATER, num(25), BOOLEAN, false), where("age > 25"));
        assertEquals(new BoundBetween(AGE, num(1), num(9), BOOLEAN, false), where("age BETWEEN 1 AND 9"));
        assertEquals(new BoundUnary(UnaryOperator.NOT,
                new BoundIn(AGE, List.of(num(1), num(2)), BOOLEAN, false), BOOLEAN, false), where("age NOT IN (1, 2)"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "salary > 1", "age > NULL", "age = NULL", "age BETWEEN 1 AND salary", "age IN (1, NULL)",
            "name LIKE NULL", "salary > 1 OR age > 1", "NOT salary > 1"})
    void aNullableOperandMakesTheResultNullable(String condition) {
        BoundExpr bound = where(condition);
        assertEquals(BOOLEAN, bound.type());
        assertTrue(bound.nullable());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "salary IS NULL", "salary IS NOT NULL", "NULL IS NULL", "name LIKE 'a%'", "name NOT LIKE 'a%'",
            "city IN ('a', 'b')", "age BETWEEN 1 AND 2.5", "TRUE", "(age > 1) = TRUE", "name < 'm'"})
    void theResultIsNotNullableWithoutANullableOperand(String condition) {
        BoundExpr bound = where(condition);
        assertEquals(BOOLEAN, bound.type());
        assertFalse(bound.nullable());
    }

    @Test
    void nullItselfIsAValidCondition() {
        assertEquals(new BoundLiteral(null, NULL, true), where("NULL"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "age ^> 'abc'", "^age", "^NOT salary", "age ^AND TRUE", "TRUE ^OR name", "age ^LIKE 'a'",
            "age NOT ^LIKE 'a'", "age ^BETWEEN 1 AND 'z'", "NULL ^BETWEEN 1 AND 'z'", "age ^IN (1, 'a')",
            "NULL NOT ^IN (1, 'a')", "(age > 1) ^= 1", "age ^+ 1", "name = 'a' AND age ^= '3'"})
    void mismatchesPointAtTheOperator(String condition) {
        assertFails(TYPE_MISMATCH, "SELECT name FROM users WHERE " + condition + ";");
    }

    @Test
    void aliasIsNotVisible() {
        assertFails(UNKNOWN_COLUMN, "SELECT age * 2 AS d FROM users WHERE ^d > 10;");
    }

    @Test
    void aggregateIsRejected() {
        assertFails(AGGREGATE_IN_WHERE, "SELECT name FROM users WHERE ^COUNT(*) > 2;");
        assertFails(AGGREGATE_IN_WHERE, "SELECT name FROM users WHERE age IN (1, -^MAX(age));");
    }

    @Test
    void whereIsCheckedBeforeSelect() {
        assertFails(UNKNOWN_COLUMN, "SELECT nope FROM users WHERE ^missing = 1;");
    }
}
