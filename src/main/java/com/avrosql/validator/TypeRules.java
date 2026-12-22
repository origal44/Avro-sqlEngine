package com.avrosql.validator;

import com.avrosql.catalog.SqlType;
import com.avrosql.validator.bound.AggregateFunction;
import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.UnaryOperator;

import java.util.List;
import java.util.Optional;

import static com.avrosql.catalog.SqlType.*;

// An empty result means the types don't fit; the Validator knows the position, so it throws.
final class TypeRules {

    private TypeRules() {
    }

    static SqlType literal(Object value) {
        return switch (value) {
            case null -> NULL;
            case Long number -> number.intValue() == number ? INT : LONG;
            case Double ignored -> DOUBLE;
            case String ignored -> STRING;
            case Boolean ignored -> BOOLEAN;
            default -> throw new IllegalArgumentException("not a literal value: " + value);
        };
    }

    static Optional<SqlType> binary(BinaryOperator op, SqlType left, SqlType right) {
        return switch (op) {
            case ADD, SUBTRACT, MULTIPLY, DIVIDE, MODULO -> promote(left, right);
            case EQUAL, NOT_EQUAL, LESS, LESS_EQUAL, GREATER, GREATER_EQUAL ->
                    booleanIf(comparable(List.of(left, right)));
            case LIKE -> booleanIf(fits(left, STRING) && fits(right, STRING));
            case AND, OR -> booleanIf(fits(left, BOOLEAN) && fits(right, BOOLEAN));
        };
    }

    static Optional<SqlType> unary(UnaryOperator op, SqlType operand) {
        return switch (op) {
            case NEGATE -> isNumericOrNull(operand) ? Optional.of(operand) : Optional.empty();
            case NOT -> booleanIf(fits(operand, BOOLEAN));
        };
    }

    static Optional<SqlType> aggregate(AggregateFunction function, SqlType input) {
        return switch (function) {
            case COUNT -> Optional.of(LONG);
            case SUM -> switch (input) {
                case INT, LONG -> Optional.of(LONG);
                case FLOAT, DOUBLE -> Optional.of(DOUBLE);
                case NULL -> Optional.of(NULL);
                case BOOLEAN, STRING, UNSUPPORTED -> Optional.empty();
            };
            case AVG -> isNumericOrNull(input) ? Optional.of(DOUBLE) : Optional.empty();
            case MIN, MAX -> input == UNSUPPORTED ? Optional.empty() : Optional.of(input);
        };
    }

    // all numeric, all STRING or all BOOLEAN; NULL goes with anything
    static boolean comparable(List<SqlType> types) {
        return types.stream().allMatch(TypeRules::isNumericOrNull)
                || types.stream().allMatch(type -> fits(type, STRING))
                || types.stream().allMatch(type -> fits(type, BOOLEAN));
    }

    static boolean fits(SqlType type, SqlType expected) {
        return type == expected || type == NULL;
    }

    // INT -> LONG -> DOUBLE; FLOAT always becomes DOUBLE, since LONG + FLOAT would lose digits
    private static Optional<SqlType> promote(SqlType a, SqlType b) {
        if (!isNumericOrNull(a) || !isNumericOrNull(b)) {
            return Optional.empty();
        }
        List<SqlType> types = List.of(a, b);
        if (types.contains(DOUBLE) || types.contains(FLOAT)) {
            return Optional.of(DOUBLE);
        }
        if (types.contains(LONG)) {
            return Optional.of(LONG);
        }
        return Optional.of(types.contains(INT) ? INT : NULL);
    }

    private static boolean isNumericOrNull(SqlType type) {
        return switch (type) {
            case INT, LONG, FLOAT, DOUBLE, NULL -> true;
            case BOOLEAN, STRING, UNSUPPORTED -> false;
        };
    }

    private static Optional<SqlType> booleanIf(boolean valid) {
        return valid ? Optional.of(BOOLEAN) : Optional.empty();
    }
}
