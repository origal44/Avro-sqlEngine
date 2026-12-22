package com.avrosql.validator;

import com.avrosql.catalog.SqlType;
import com.avrosql.validator.bound.AggregateFunction;
import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;

import static com.avrosql.catalog.SqlType.*;
import static org.junit.jupiter.api.Assertions.*;

class TypeRulesTest {

    @Test
    void literalTypes() {
        assertEquals(INT, TypeRules.literal(30L));
        assertEquals(INT, TypeRules.literal((long) Integer.MAX_VALUE));
        assertEquals(LONG, TypeRules.literal(Integer.MAX_VALUE + 1L));
        assertEquals(DOUBLE, TypeRules.literal(3.5));
        assertEquals(STRING, TypeRules.literal("abc"));
        assertEquals(BOOLEAN, TypeRules.literal(true));
        assertEquals(NULL, TypeRules.literal(null));
    }

    // an empty last column means the types don't fit
    @ParameterizedTest
    @CsvSource({
            "INT, INT, INT", "INT, LONG, LONG", "INT, DOUBLE, DOUBLE", "LONG, DOUBLE, DOUBLE",
            "FLOAT, INT, DOUBLE", "LONG, FLOAT, DOUBLE", "FLOAT, FLOAT, DOUBLE",
            "INT, NULL, INT", "FLOAT, NULL, DOUBLE", "NULL, NULL, NULL",
            "STRING, INT,", "STRING, STRING,", "BOOLEAN, INT,", "BOOLEAN, BOOLEAN,", "STRING, NULL,",
            "UNSUPPORTED, INT,", "UNSUPPORTED, NULL,"})
    void arithmetic(SqlType a, SqlType b, SqlType result) {
        for (BinaryOperator op : List.of(BinaryOperator.ADD, BinaryOperator.SUBTRACT, BinaryOperator.MULTIPLY,
                BinaryOperator.DIVIDE, BinaryOperator.MODULO)) {
            assertEquals(Optional.ofNullable(result), TypeRules.binary(op, a, b));
            assertEquals(Optional.ofNullable(result), TypeRules.binary(op, b, a));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "INT, DOUBLE, true", "FLOAT, LONG, true", "STRING, STRING, true", "BOOLEAN, BOOLEAN, true",
            "STRING, NULL, true", "BOOLEAN, NULL, true", "INT, NULL, true", "NULL, NULL, true",
            "STRING, INT, false", "BOOLEAN, INT, false", "BOOLEAN, STRING, false",
            "UNSUPPORTED, UNSUPPORTED, false", "UNSUPPORTED, NULL, false"})
    void comparisons(SqlType a, SqlType b, boolean fits) {
        Optional<SqlType> expected = fits ? Optional.of(BOOLEAN) : Optional.empty();
        for (BinaryOperator op : List.of(BinaryOperator.EQUAL, BinaryOperator.NOT_EQUAL, BinaryOperator.LESS,
                BinaryOperator.LESS_EQUAL, BinaryOperator.GREATER, BinaryOperator.GREATER_EQUAL)) {
            assertEquals(expected, TypeRules.binary(op, a, b));
            assertEquals(expected, TypeRules.binary(op, b, a));
        }
    }

    @Test
    void nullDoesNotHideAMismatchInAList() {
        assertTrue(TypeRules.comparable(List.of(NULL, INT, DOUBLE)));
        assertFalse(TypeRules.comparable(List.of(NULL, INT, STRING)));
    }

    @ParameterizedTest
    @EnumSource(SqlType.class)
    void likeTakesStringsAndLogicTakesBooleans(SqlType type) {
        assertEquals(type == STRING || type == NULL, TypeRules.binary(BinaryOperator.LIKE, type, STRING).isPresent());
        assertEquals(type == BOOLEAN || type == NULL, TypeRules.binary(BinaryOperator.AND, type, BOOLEAN).isPresent());
        assertEquals(type == BOOLEAN || type == NULL, TypeRules.binary(BinaryOperator.OR, BOOLEAN, type).isPresent());
        assertEquals(type == BOOLEAN || type == NULL, TypeRules.unary(UnaryOperator.NOT, type).isPresent());
    }

    @Test
    void negateKeepsTheType() {
        for (SqlType type : List.of(INT, LONG, FLOAT, DOUBLE, NULL)) {
            assertEquals(Optional.of(type), TypeRules.unary(UnaryOperator.NEGATE, type));
        }
        for (SqlType type : List.of(STRING, BOOLEAN, UNSUPPORTED)) {
            assertEquals(Optional.empty(), TypeRules.unary(UnaryOperator.NEGATE, type));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "COUNT, STRING, LONG", "COUNT, NULL, LONG",
            "SUM, INT, LONG", "SUM, LONG, LONG", "SUM, FLOAT, DOUBLE", "SUM, DOUBLE, DOUBLE", "SUM, NULL, NULL",
            "SUM, STRING,", "SUM, BOOLEAN,",
            "AVG, INT, DOUBLE", "AVG, FLOAT, DOUBLE", "AVG, NULL, DOUBLE", "AVG, STRING,", "AVG, BOOLEAN,",
            "MIN, INT, INT", "MIN, FLOAT, FLOAT", "MAX, STRING, STRING", "MAX, BOOLEAN, BOOLEAN", "MAX, NULL, NULL"})
    void aggregates(AggregateFunction function, SqlType input, SqlType result) {
        assertEquals(Optional.ofNullable(result), TypeRules.aggregate(function, input));
    }
}
