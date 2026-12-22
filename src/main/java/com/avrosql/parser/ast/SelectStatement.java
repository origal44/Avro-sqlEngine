package com.avrosql.parser.ast;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

// '*' is the selectAll flag, not an item; starPosition is UNKNOWN without it.
// An empty groupBy or orderBy means the clause is absent.
public record SelectStatement(boolean distinct, boolean selectAll, List<SelectItem> items, String table,
                              Optional<Expr> where, List<Expr> groupBy, Optional<Expr> having,
                              List<OrderItem> orderBy, Optional<Long> limit, Optional<Long> offset,
                              Position starPosition) {

    public SelectStatement {
        items = List.copyOf(items); // also rejects null items
        groupBy = List.copyOf(groupBy);
        orderBy = List.copyOf(orderBy);
        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(where, "where");
        Objects.requireNonNull(having, "having");
        Objects.requireNonNull(limit, "limit");
        Objects.requireNonNull(offset, "offset");
        Objects.requireNonNull(starPosition, "starPosition");
        if (selectAll && !items.isEmpty()) {
            throw new InvalidAstException("SELECT * cannot also list columns");
        }
        if (!selectAll && items.isEmpty()) {
            throw new InvalidAstException("select list must not be empty");
        }
        if (!selectAll && !starPosition.equals(Position.UNKNOWN)) {
            throw new InvalidAstException("only SELECT * has a star position");
        }
        if (offset.isPresent() && limit.isEmpty()) {
            throw new InvalidAstException("OFFSET needs LIMIT");
        }
        if (limit.orElse(0L) < 0 || offset.orElse(0L) < 0) {
            throw new InvalidAstException("LIMIT and OFFSET must not be negative");
        }
    }

    public SelectStatement(boolean distinct, boolean selectAll, List<SelectItem> items, String table,
                           Optional<Expr> where, List<Expr> groupBy, Optional<Expr> having,
                           List<OrderItem> orderBy, Optional<Long> limit, Optional<Long> offset) {
        this(distinct, selectAll, items, table, where, groupBy, having, orderBy, limit, offset, Position.UNKNOWN);
    }

    public static SelectStatement all(String table) {
        return new SelectStatement(false, true, List.of(), table, Optional.empty(), List.of(), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty());
    }

    public static SelectStatement of(List<SelectItem> items, String table) {
        return new SelectStatement(false, false, items, table, Optional.empty(), List.of(), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty());
    }

    public SelectStatement withDistinct() {
        return new SelectStatement(true, selectAll, items, table, where, groupBy, having, orderBy, limit, offset,
                starPosition);
    }

    public SelectStatement withWhere(Expr condition) {
        return new SelectStatement(distinct, selectAll, items, table, Optional.of(condition), groupBy, having,
                orderBy, limit, offset, starPosition);
    }

    public SelectStatement withGroupBy(List<Expr> keys) {
        return new SelectStatement(distinct, selectAll, items, table, where, keys, having, orderBy, limit, offset,
                starPosition);
    }

    public SelectStatement withHaving(Expr condition) {
        return new SelectStatement(distinct, selectAll, items, table, where, groupBy, Optional.of(condition),
                orderBy, limit, offset, starPosition);
    }

    public SelectStatement withOrderBy(List<OrderItem> order) {
        return new SelectStatement(distinct, selectAll, items, table, where, groupBy, having, order, limit, offset,
                starPosition);
    }

    public SelectStatement withLimit(long rows) {
        return new SelectStatement(distinct, selectAll, items, table, where, groupBy, having, orderBy,
                Optional.of(rows), offset, starPosition);
    }

    public SelectStatement withOffset(long rows) {
        return new SelectStatement(distinct, selectAll, items, table, where, groupBy, having, orderBy, limit,
                Optional.of(rows), starPosition);
    }
}
