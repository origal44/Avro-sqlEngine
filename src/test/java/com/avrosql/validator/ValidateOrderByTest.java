package com.avrosql.validator;

import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.BoundBinary;
import com.avrosql.validator.bound.BoundColumnRef;
import com.avrosql.validator.bound.BoundLiteral;
import com.avrosql.validator.bound.BoundOrderItem;
import com.avrosql.validator.bound.BoundSelect;
import com.avrosql.validator.bound.SortDirection;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.avrosql.catalog.SqlType.*;
import static com.avrosql.exception.ErrorCode.*;
import static com.avrosql.validator.Validation.*;
import static org.junit.jupiter.api.Assertions.*;

class ValidateOrderByTest {

    private static final BoundColumnRef AGE = new BoundColumnRef("age", 1, INT, false);
    private static final BoundLiteral TWO = new BoundLiteral(2, INT, false);
    private static final BoundBinary DOUBLE_AGE = new BoundBinary(AGE, BinaryOperator.MULTIPLY, TWO, INT, false);

    @Test
    void aliasStandsForItsExpression() {
        BoundSelect s = validate("SELECT age * 2 AS d FROM users ORDER BY D DESC;");
        assertEquals(List.of(new BoundOrderItem(DOUBLE_AGE, SortDirection.DESC)), s.orderBy());
        assertTrue(s.hiddenSortColumns().isEmpty());
    }

    @Test
    void aliasWinsOverAColumn() {
        BoundSelect s = validate("SELECT age * 2 AS age FROM users ORDER BY age;");
        assertEquals(List.of(new BoundOrderItem(DOUBLE_AGE, SortDirection.ASC)), s.orderBy());
    }

    @Test
    void aliasWorksInsideAnExpression() {
        BoundSelect s = validate("SELECT age * 2 AS d FROM users ORDER BY d * 2;");
        BoundBinary twice = new BoundBinary(DOUBLE_AGE, BinaryOperator.MULTIPLY, TWO, INT, false);
        assertEquals(twice, s.orderBy().getFirst().expression());
        assertEquals(List.of(twice), s.hiddenSortColumns());
    }

    @Test
    void columnOutsideTheOutputIsHidden() {
        BoundSelect s = validate("SELECT name FROM users ORDER BY age, name, age DESC;");
        assertEquals(List.of(AGE), s.hiddenSortColumns());
        assertEquals(1, s.columns().size());
        assertEquals(3, s.orderBy().size());
    }

    @Test
    void aNumberIsAConstantAndNotAColumnNumber() {
        assertEquals(new BoundLiteral(1, INT, false),
                validate("SELECT name FROM users ORDER BY 1;").orderBy().getFirst().expression());
    }

    @Test
    void distinctAllowsOnlyOutputExpressions() {
        assertFails(ORDER_BY_NOT_IN_SELECT, "SELECT DISTINCT name FROM users ORDER BY ^age;");
        assertFails(ORDER_BY_NOT_IN_SELECT, "SELECT DISTINCT age FROM users ORDER BY age, age ^+ 1;");
        assertTrue(validate("SELECT DISTINCT name, age * 2 AS d FROM users ORDER BY d, NAME, AGE * 2;")
                .hiddenSortColumns().isEmpty());
    }

    @Test
    void duplicateAliasFailsOnlyWhenUsed() {
        assertFails(AMBIGUOUS_COLUMN, "SELECT age AS x, name AS X FROM users ORDER BY ^x;");
        assertFails(AMBIGUOUS_COLUMN, "SELECT age AS x, name AS x FROM users ORDER BY age + ^x;");
        assertEquals(2, validate("SELECT age AS x, name AS x FROM users ORDER BY age;").columns().size());
    }

    @Test
    void unknownColumn() {
        assertFails(UNKNOWN_COLUMN, "SELECT name FROM users ORDER BY ^phone;");
    }
}
