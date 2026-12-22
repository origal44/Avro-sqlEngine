package com.avrosql.cli;

import com.avrosql.validator.bound.BoundAggregate;
import com.avrosql.validator.bound.BoundBetween;
import com.avrosql.validator.bound.BoundBinary;
import com.avrosql.validator.bound.BoundColumnRef;
import com.avrosql.validator.bound.BoundExpr;
import com.avrosql.validator.bound.BoundGroupKey;
import com.avrosql.validator.bound.BoundIn;
import com.avrosql.validator.bound.BoundIsNull;
import com.avrosql.validator.bound.BoundLiteral;
import com.avrosql.validator.bound.BoundOrderItem;
import com.avrosql.validator.bound.BoundSelect;
import com.avrosql.validator.bound.BoundUnary;
import com.avrosql.validator.bound.OutputColumn;

import java.util.List;

// Like AstPrinter, with the type of every node: "INT", or "INT?" when it can be NULL.
public final class BoundPrinter {

    private static final String INDENT = "  ";

    private BoundPrinter() {
    }

    public static String print(BoundSelect s) {
        StringBuilder out = new StringBuilder();
        line(out, 0, s.distinct() ? "BoundSelect DISTINCT" : "BoundSelect");
        s.where().ifPresent(condition -> clause(out, "WHERE", List.of(condition)));
        if (s.grouped() && s.groupBy().isEmpty()) {
            line(out, 1, "GROUP BY nothing: the whole table is one group");
        }
        clause(out, "GROUP BY", s.groupBy());
        s.having().ifPresent(condition -> clause(out, "HAVING", List.of(condition)));
        line(out, 1, "SELECT");
        for (OutputColumn column : s.columns()) {
            line(out, 2, column.name() + " =");
            expr(out, 3, column.expression());
        }
        if (!s.orderBy().isEmpty()) {
            line(out, 1, "ORDER BY");
            for (BoundOrderItem item : s.orderBy()) {
                line(out, 2, item.direction().name());
                expr(out, 3, item.expression());
            }
        }
        clause(out, "Hidden sort columns", s.hiddenSortColumns());
        s.limit().ifPresent(rows -> line(out, 1, "LIMIT " + rows));
        s.offset().ifPresent(rows -> line(out, 1, "OFFSET " + rows));
        return out.toString();
    }

    private static void clause(StringBuilder out, String title, List<BoundExpr> expressions) {
        if (expressions.isEmpty()) {
            return;
        }
        line(out, 1, title);
        expressions.forEach(e -> expr(out, 2, e));
    }

    private static void expr(StringBuilder out, int depth, BoundExpr e) {
        switch (e) {
            case BoundColumnRef c -> node(out, depth, "Column " + c.name() + " #" + c.index(), e, List.of());
            case BoundGroupKey k -> node(out, depth, "GroupKey " + k.index(), e, List.of());
            case BoundLiteral l -> node(out, depth, "Literal " + literal(l.value()), e, List.of());
            case BoundBinary b -> node(out, depth, b.op().name(), e, List.of(b.left(), b.right()));
            case BoundUnary u -> node(out, depth, u.op().name(), e, List.of(u.operand()));
            case BoundIsNull n -> node(out, depth, "IS NULL", e, List.of(n.operand()));
            case BoundBetween b -> node(out, depth, "BETWEEN", e, List.of(b.value(), b.low(), b.high()));
            case BoundIn in -> {
                node(out, depth, "IN", e, List.of(in.value()));
                in.values().forEach(value -> expr(out, depth + 1, value));
            }
            case BoundAggregate a -> node(out, depth, a.function() + (a.argument().isEmpty() ? "(*)" : ""), e,
                    a.argument().map(List::of).orElse(List.of()));
        }
    }

    private static void node(StringBuilder out, int depth, String label, BoundExpr e, List<BoundExpr> children) {
        line(out, depth, label + " : " + e.type() + (e.nullable() ? "?" : ""));
        children.forEach(child -> expr(out, depth + 1, child));
    }

    private static String literal(Object value) {
        return value instanceof String text ? "'" + text + "'" : String.valueOf(value).toUpperCase();
    }

    private static void line(StringBuilder out, int depth, String text) {
        out.append(INDENT.repeat(depth)).append(text).append(System.lineSeparator());
    }
}
