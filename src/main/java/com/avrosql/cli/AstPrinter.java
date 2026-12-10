package com.avrosql.cli;

import com.avrosql.parser.ast.Aggregate;
import com.avrosql.parser.ast.Between;
import com.avrosql.parser.ast.Binary;
import com.avrosql.parser.ast.ColumnRef;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.In;
import com.avrosql.parser.ast.IsNull;
import com.avrosql.parser.ast.Literal;
import com.avrosql.parser.ast.OrderItem;
import com.avrosql.parser.ast.SelectItem;
import com.avrosql.parser.ast.SelectStatement;
import com.avrosql.parser.ast.Unary;

// Prints the tree with one node per line; children are indented under their parent.
public final class AstPrinter {

    private static final String INDENT = "  ";

    private AstPrinter() {
    }

    public static String print(SelectStatement s) {
        StringBuilder out = new StringBuilder();
        line(out, 0, "SelectStatement");
        int depth = 1;
        if (s.distinct()) {
            line(out, depth, "DISTINCT");
        }
        if (s.selectAll()) {
            line(out, depth, "SELECT *");
        } else {
            line(out, depth, "SELECT");
            s.items().forEach(item -> item(out, depth + 1, item));
        }
        line(out, depth, "FROM " + s.table());
        s.where().ifPresent(condition -> node(out, depth, "WHERE", condition));
        if (!s.groupBy().isEmpty()) {
            line(out, depth, "GROUP BY");
            s.groupBy().forEach(e -> expr(out, depth + 1, e));
        }
        s.having().ifPresent(condition -> node(out, depth, "HAVING", condition));
        if (!s.orderBy().isEmpty()) {
            line(out, depth, "ORDER BY");
            s.orderBy().forEach(item -> order(out, depth + 1, item));
        }
        s.limit().ifPresent(rows -> line(out, depth, "LIMIT " + rows));
        s.offset().ifPresent(rows -> line(out, depth, "OFFSET " + rows));
        return out.toString();
    }

    private static void item(StringBuilder out, int depth, SelectItem item) {
        if (item.alias().isEmpty()) {
            expr(out, depth, item.expression());
            return;
        }
        node(out, depth, "AS " + item.alias().get(), item.expression());
    }

    private static void order(StringBuilder out, int depth, OrderItem item) {
        node(out, depth, item.direction().name(), item.expression());
    }

    // no default branch: a new Expr type must fail to compile here until it is handled
    private static void expr(StringBuilder out, int depth, Expr expression) {
        switch (expression) {
            case ColumnRef c -> line(out, depth, "Column " + c.name());
            case Literal l -> line(out, depth, "Literal " + literal(l.value()));
            case Binary b -> node(out, depth, "Binary " + b.op(), b.left(), b.right());
            case Unary u -> node(out, depth, "Unary " + u.op(), u.operand());
            case IsNull n -> node(out, depth, "IsNull", n.operand());
            case Between b -> node(out, depth, "Between", b.value(), b.low(), b.high());
            case In in -> {
                node(out, depth, "In", in.value());
                in.values().forEach(value -> expr(out, depth + 1, value));
            }
            case Aggregate a -> {
                if (a.argument().isEmpty()) {
                    line(out, depth, "Aggregate " + a.function() + "(*)");
                } else {
                    node(out, depth, "Aggregate " + a.function(), a.argument().get());
                }
            }
        }
    }

    private static void node(StringBuilder out, int depth, String label, Expr... children) {
        line(out, depth, label);
        for (Expr child : children) {
            expr(out, depth + 1, child);
        }
    }

    private static String literal(Object value) {
        return value instanceof String text ? "'" + text + "'" : String.valueOf(value).toUpperCase();
    }

    private static void line(StringBuilder out, int depth, String text) {
        out.append(INDENT.repeat(depth)).append(text).append(System.lineSeparator());
    }
}
