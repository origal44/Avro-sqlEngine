package com.avrosql.validator;

import com.avrosql.catalog.Column;
import com.avrosql.catalog.SqlType;
import com.avrosql.catalog.TableSchema;
import com.avrosql.exception.ErrorCode;
import com.avrosql.parser.ast.ColumnRef;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.SelectItem;
import com.avrosql.validator.bound.BoundColumnRef;
import com.avrosql.validator.bound.BoundExpr;
import com.avrosql.validator.bound.BoundGroupKey;
import com.avrosql.validator.bound.OutputColumn;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// What one clause can see. Keys are normalized expressions, not only names: GROUP BY age * 2 makes age * 2 visible.
final class Scope {

    private final TableSchema table;
    private final Scope parent;
    private final Map<Expr, BoundExpr> visible = new HashMap<>();
    private final Set<Expr> ambiguous = new HashSet<>();

    private Scope(TableSchema table, Scope parent) {
        this.table = table;
        this.parent = parent;
    }

    static Scope ofTable(TableSchema table) {
        Scope scope = new Scope(table, null);
        for (Column c : table.columns()) {
            if (c.type() != SqlType.UNSUPPORTED) {
                scope.visible.put(Exprs.normalized(new ColumnRef(c.name())),
                        new BoundColumnRef(c.name(), c.index(), c.type(), c.nullable()));
            }
        }
        return scope;
    }

    // no parent: the table's columns must not be reachable from here
    static Scope ofGroups(TableSchema table, List<Expr> keys, List<BoundExpr> boundKeys) {
        Scope scope = new Scope(table, null);
        for (int i = 0; i < keys.size(); i++) {
            BoundExpr key = boundKeys.get(i);
            scope.visible.putIfAbsent(Exprs.normalized(keys.get(i)), new BoundGroupKey(i, key.type(), key.nullable()));
        }
        return scope;
    }

    Scope withAliases(List<SelectItem> items, List<OutputColumn> columns) {
        Scope scope = new Scope(table, this);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).alias().isEmpty()) {
                continue;
            }
            Expr alias = Exprs.normalized(new ColumnRef(items.get(i).alias().get()));
            if (scope.visible.put(alias, columns.get(i).expression()) != null) {
                scope.ambiguous.add(alias);
            }
        }
        return scope;
    }

    // an aggregate reads the rows of the group, so every column is visible inside it
    Scope insideAggregate() {
        return ofTable(table);
    }

    Optional<BoundExpr> find(Expr e) {
        return findNormalized(Exprs.normalized(e));
    }

    BoundExpr resolve(ColumnRef column) {
        return find(column).orElseThrow(() -> notVisible(column));
    }

    private Optional<BoundExpr> findNormalized(Expr e) {
        if (ambiguous.contains(e)) {
            return Optional.empty();
        }
        BoundExpr found = visible.get(e);
        if (found != null) {
            return Optional.of(found);
        }
        // the parent would read an alias inside e as the column it hides
        if (parent == null || mentionsVisible(e)) {
            return Optional.empty();
        }
        return parent.findNormalized(e);
    }

    private boolean mentionsVisible(Expr e) {
        return visible.containsKey(e) || Exprs.children(e).stream().anyMatch(this::mentionsVisible);
    }

    private SemanticException notVisible(ColumnRef column) {
        String name = column.name();
        if (ambiguous.contains(Exprs.normalized(column))) {
            return new SemanticException(ErrorCode.AMBIGUOUS_COLUMN,
                    "'%s' is the alias of more than one column".formatted(name), column.position());
        }
        Optional<Column> inTable = table.find(name);
        if (inTable.isEmpty()) {
            return new SemanticException(ErrorCode.UNKNOWN_COLUMN,
                    "Unknown column '%s'".formatted(name), column.position());
        }
        if (inTable.get().type() == SqlType.UNSUPPORTED) {
            return new SemanticException(ErrorCode.UNSUPPORTED_COLUMN_TYPE,
                    "Column '%s' has a type that can't be queried".formatted(name), column.position());
        }
        return new SemanticException(ErrorCode.NOT_GROUPED,
                "Column '%s' must be in GROUP BY or inside an aggregate".formatted(name), column.position());
    }
}
