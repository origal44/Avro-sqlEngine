package com.avrosql.validator;

import com.avrosql.catalog.AvroCatalog;
import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.Lexer;
import com.avrosql.parser.Parser;
import com.avrosql.validator.bound.BoundSelect;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// The spec's own examples, word for word, on the real data/users.avro.
class ValidatorSpecTest {

    private static BoundSelect validate(String sql) {
        return new Validator(new AvroCatalog(Path.of("data"))).validate(new Parser(new Lexer(sql).tokenize()).parse());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "SELECT phone FROM users;                                    | UNKNOWN_COLUMN",
            "SELECT age * 2 AS d FROM users WHERE d > 10;                | UNKNOWN_COLUMN",
            "SELECT tags FROM users;                                     | UNSUPPORTED_COLUMN_TYPE",
            "SELECT name FROM users WHERE age > 'abc';                   | TYPE_MISMATCH",
            "SELECT name + 5 FROM users;                                 | TYPE_MISMATCH",
            "SELECT name FROM users WHERE age;                           | TYPE_MISMATCH",
            "SELECT name FROM users WHERE NOT salary;                    | TYPE_MISMATCH",
            "SELECT SUM(city) FROM users;                                | TYPE_MISMATCH",
            "SELECT name, COUNT(*) FROM users;                           | NOT_GROUPED",
            "SELECT city, name FROM users GROUP BY city;                 | NOT_GROUPED",
            "SELECT city FROM users GROUP BY city HAVING age > 30;       | NOT_GROUPED",
            "SELECT SUM(salary) AS pay FROM users HAVING pay > 100;      | UNKNOWN_COLUMN",
            "SELECT name FROM users WHERE COUNT(*) > 2;                  | AGGREGATE_IN_WHERE",
            "SELECT COUNT(SUM(age)) FROM users;                          | NESTED_AGGREGATE",
            "SELECT DISTINCT name FROM users ORDER BY age;               | ORDER_BY_NOT_IN_SELECT"})
    void mustFail(String sql, ErrorCode code) {
        assertEquals(code, assertThrows(SemanticException.class, () -> validate(sql)).code());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT age * 2 AS d FROM users ORDER BY d;",
            "SELECT name FROM users ORDER BY age;",
            "SELECT city, AVG(salary) FROM users GROUP BY city;",
            "SELECT COUNT(*) FROM users;",
            "SELECT COUNT(*) FROM users HAVING COUNT(*) > 5;",
            "SELECT name FROM users WHERE age > NULL;",
            "SELECT name FROM users WHERE age = NULL;",
            "SELECT age * 2 AS age FROM users ORDER BY age;",
            "SELECT * FROM users;",
            "SELECT city, AVG(salary) AS avg_pay FROM users WHERE age > 25 GROUP BY city HAVING COUNT(*) > 2 ORDER BY avg_pay DESC LIMIT 5;"})
    void mustPass(String sql) {
        assertFalse(validate(sql).columns().isEmpty());
    }
}
