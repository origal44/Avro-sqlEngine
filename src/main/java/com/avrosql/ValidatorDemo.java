package com.avrosql;

import com.avrosql.catalog.AvroCatalog;
import com.avrosql.catalog.Column;
import com.avrosql.cli.BoundPrinter;
import com.avrosql.cli.Terminal;
import com.avrosql.exception.QueryException;
import com.avrosql.lexer.Lexer;
import com.avrosql.parser.Parser;
import com.avrosql.validator.Validator;

import java.nio.file.Path;
import java.util.stream.Collectors;

public final class ValidatorDemo {

    private static final String DEFAULT_FOLDER = "data";
    private static final String INTRO = "Type a query on one line, ending with ';'. It is checked, not executed.";
    private static final String TYPES_HINT = "In the output, INT? means an INT that can be NULL, and #1 is a column index.";
    private static final String EXIT_HINT = "Enter an empty line to exit.";
    private static final String PROMPT = "sql> ";
    private static final String GOODBYE = "Goodbye.";
    private static final String INDENT = "  ";

    private final AvroCatalog catalog;

    ValidatorDemo(AvroCatalog catalog) {
        this.catalog = catalog;
    }

    // the first argument is the folder with the .avro files
    public static void main(String[] args) {
        Path folder = Path.of(args.length > 0 ? args[0] : DEFAULT_FOLDER);
        new ValidatorDemo(new AvroCatalog(folder)).run(new Terminal(System.in, System.out));
    }

    void run(Terminal terminal) {
        terminal.println("Tables:");
        catalog.tableNames().forEach(name -> terminal.println(INDENT + describeTable(name)));
        terminal.println(INTRO);
        terminal.println(TYPES_HINT);
        while (true) {
            terminal.println(EXIT_HINT);
            String sql = terminal.readLine(PROMPT);
            if (sql == null || sql.isBlank()) {
                terminal.println(GOODBYE);
                return;
            }
            terminal.println(describe(sql));
        }
    }

    String describe(String sql) {
        try {
            return BoundPrinter.print(new Validator(catalog).validate(new Parser(new Lexer(sql).tokenize()).parse()));
        } catch (QueryException e) {
            return describeError(sql, e);
        }
    }

    // one bad file must not hide the other tables
    private String describeTable(String name) {
        try {
            return catalog.getTable(name).schema().columns().stream()
                    .map(ValidatorDemo::describeColumn)
                    .collect(Collectors.joining(", ", name + "(", ")"));
        } catch (QueryException e) {
            return name + ": " + e.getMessage();
        }
    }

    private static String describeColumn(Column column) {
        return column.name() + " " + column.type() + (column.nullable() ? "?" : "");
    }

    private static String describeError(String sql, QueryException e) {
        String error = INDENT + e.code() + ": " + e.getMessage();
        if (e.column() < 1) {
            return error;
        }
        return String.join(System.lineSeparator(), INDENT + sql, INDENT + " ".repeat(e.column() - 1) + "^", error);
    }
}
