package com.avrosql;

import com.avrosql.cli.AstPrinter;
import com.avrosql.cli.Terminal;
import com.avrosql.exception.QueryException;
import com.avrosql.lexer.Lexer;
import com.avrosql.parser.Parser;

import static com.avrosql.ParserDemoText.*;

public final class ParserDemo {

    public static void main(String[] args) {
        run(new Terminal(System.in, System.out));
    }

    static void run(Terminal terminal) {
        terminal.println(BANNER);
        terminal.println(INTRO);
        terminal.println(EXIT_HINT);
        while (true) {
            String sql = terminal.readLine(PROMPT);
            if (sql == null || sql.isBlank()) {
                terminal.println(GOODBYE);
                return;
            }
            terminal.println(describe(sql));
            terminal.println(EXIT_HINT);
        }
    }

    // the tree, or the query with a ^ under the bad spot
    static String describe(String sql) {
        try {
            return AstPrinter.print(new Parser(new Lexer(sql).tokenize()).parse());
        } catch (QueryException e) {
            return pointAt(sql, e.column(), e.getMessage());
        }
    }

    private static String pointAt(String sql, int column, String message) {
        return INDENT + sql + System.lineSeparator()
                + INDENT + " ".repeat(column - 1) + ERROR_MARKER + System.lineSeparator()
                + INDENT + ERROR_LABEL + message;
    }
}
