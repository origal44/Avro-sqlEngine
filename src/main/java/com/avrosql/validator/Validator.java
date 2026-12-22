package com.avrosql.validator;

import com.avrosql.catalog.Catalog;
import com.avrosql.catalog.Column;
import com.avrosql.catalog.SqlType;
import com.avrosql.catalog.TableEntry;
import com.avrosql.catalog.TableSchema;
import com.avrosql.exception.ErrorCode;
import com.avrosql.lexer.token.TokenType;
import com.avrosql.parser.ast.Aggregate;
import com.avrosql.parser.ast.Between;
import com.avrosql.parser.ast.Binary;
import com.avrosql.parser.ast.ColumnRef;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.In;
import com.avrosql.parser.ast.InvalidAstException;
import com.avrosql.parser.ast.IsNull;
import com.avrosql.parser.ast.Literal;
import com.avrosql.parser.ast.OrderItem;
import com.avrosql.parser.ast.Position;
import com.avrosql.parser.ast.SelectItem;
import com.avrosql.parser.ast.SelectStatement;
import com.avrosql.parser.ast.Unary;
import com.avrosql.validator.bound.AggregateFunction;
import com.avrosql.validator.bound.BinaryOperator;
import com.avrosql.validator.bound.BoundAggregate;
import com.avrosql.validator.bound.BoundBetween;
import com.avrosql.validator.bound.BoundBinary;
import com.avrosql.validator.bound.BoundExpr;
import com.avrosql.validator.bound.BoundIn;
import com.avrosql.validator.bound.BoundIsNull;
import com.avrosql.validator.bound.BoundLiteral;
import com.avrosql.validator.bound.BoundOrderItem;
import com.avrosql.validator.bound.BoundSelect;
import com.avrosql.validator.bound.BoundUnary;
import com.avrosql.validator.bound.OutputColumn;
import com.avrosql.validator.bound.SortDirection;
import com.avrosql.validator.bound.UnaryOperator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public final class Validator {

    private static final String UNNAMED = "?column?"; // as in PostgreSQL

    private final Catalog catalog;

    public Validator(Catalog catalog) {
        this.catalog = catalog;
    }

    // clauses run in SQL's execution order, so each one sees only what the earlier ones produced
    public BoundSelect validate(SelectStatement stmt) {
        TableEntry entry = catalog.getTable(stmt.table());
        TableSchema table = entry.schema();
        Scope tableScope = Scope.ofTable(table);

        Optional<BoundExpr> where = stmt.where().map(condition -> bindWhere(condition, tableScope));
        List<BoundExpr> groupBy = stmt.groupBy().stream().map(key -> bindGroupKey(key, tableScope)).toList();

        boolean grouped = isGrouped(stmt);
        Scope rowScope = grouped ? Scope.ofGroups(table, stmt.groupBy(), groupBy) : tableScope;
        Optional<BoundExpr> having = stmt.having().map(condition -> bindCondition("HAVING", condition, rowScope));

        List<SelectItem> items = stmt.selectAll() ? expandStar(table, stmt.starPosition()) : stmt.items();
        List<OutputColumn> columns = items.stream()
                .map(item -> new OutputColumn(outputName(item, table), bind(item.expression(), rowScope)))
                .toList();

        List<BoundOrderItem> orderBy = new ArrayList<>();
        List<BoundExpr> hidden = new ArrayList<>();
        bindOrderBy(stmt, rowScope.withAliases(items, columns), columns, orderBy, hidden);

        return new BoundSelect(entry, stmt.distinct(), where, grouped, groupBy, having, columns, orderBy, hidden,
                stmt.limit(), stmt.offset());
    }

    private static BoundExpr bindWhere(Expr condition, Scope scope) {
        rejectAggregates(condition, ErrorCode.AGGREGATE_IN_WHERE, "WHERE can't contain an aggregate; use HAVING");
        return bindCondition("WHERE", condition, scope);
    }

    private static BoundExpr bindGroupKey(Expr key, Scope scope) {
        rejectAggregates(key, ErrorCode.AGGREGATE_IN_GROUP_BY, "GROUP BY can't contain an aggregate");
        return bind(key, scope);
    }

    private static BoundExpr bindCondition(String clause, Expr condition, Scope scope) {
        BoundExpr bound = bind(condition, scope);
        if (!TypeRules.fits(bound.type(), SqlType.BOOLEAN)) {
            throw mismatch("%s needs a BOOLEAN condition but this is %s".formatted(clause, bound.type()),
                    condition.position());
        }
        return bound;
    }

    // HAVING filters groups, so it groups the query even without an aggregate
    private static boolean isGrouped(SelectStatement stmt) {
        return !stmt.groupBy().isEmpty() || stmt.having().isPresent()
                || Stream.concat(stmt.items().stream().map(SelectItem::expression),
                                stmt.orderBy().stream().map(OrderItem::expression))
                        .anyMatch(e -> Exprs.firstAggregate(e).isPresent());
    }

    private static List<SelectItem> expandStar(TableSchema table, Position star) {
        List<SelectItem> items = table.columns().stream()
                .filter(column -> column.type() != SqlType.UNSUPPORTED)
                .map(column -> SelectItem.of(new ColumnRef(column.name(), star)))
                .toList();
        if (items.isEmpty()) {
            throw new SemanticException(ErrorCode.UNSUPPORTED_COLUMN_TYPE,
                    "The table has no columns that can be queried", star);
        }
        return items;
    }

    private static String outputName(SelectItem item, TableSchema table) {
        return item.alias().orElseGet(() -> switch (item.expression()) {
            // spelled as in the table, not as in the query
            case ColumnRef c -> table.find(c.name()).map(Column::name).orElse(c.name());
            case Aggregate a -> a.function().name().toLowerCase(Locale.ROOT);
            case Literal l -> UNNAMED;
            case Binary b -> UNNAMED;
            case Unary u -> UNNAMED;
            case IsNull n -> UNNAMED;
            case Between b -> UNNAMED;
            case In in -> UNNAMED;
        });
    }

    private static void bindOrderBy(SelectStatement stmt, Scope scope, List<OutputColumn> columns,
                                    List<BoundOrderItem> orderBy, List<BoundExpr> hidden) {
        List<BoundExpr> output = columns.stream().map(OutputColumn::expression).toList();
        for (OrderItem item : stmt.orderBy()) {
            BoundExpr bound = bind(item.expression(), scope);
            orderBy.add(new BoundOrderItem(bound, direction(item.direction())));
            if (output.contains(bound) || hidden.contains(bound)) {
                continue;
            }
            // DISTINCT merges rows, so a value outside the output isn't unique per row
            if (stmt.distinct()) {
                throw new SemanticException(ErrorCode.ORDER_BY_NOT_IN_SELECT,
                        "With DISTINCT, ORDER BY can only use what SELECT returns", item.expression().position());
            }
            hidden.add(bound);
        }
    }

    private static BoundExpr bind(Expr e, Scope scope) {
        // e may be a whole GROUP BY key, like age * 2
        Optional<BoundExpr> known = scope.find(e);
        if (known.isPresent()) {
            return known.get();
        }
        return switch (e) {
            case ColumnRef c -> scope.resolve(c);
            case Literal l -> bindLiteral(l);
            case Binary b -> bindBinary(b, scope);
            case Unary u -> bindUnary(u, scope);
            case IsNull n -> new BoundIsNull(bind(n.operand(), scope), SqlType.BOOLEAN, false);
            case Between b -> bindBetween(b, scope);
            case In in -> bindIn(in, scope);
            case Aggregate a -> bindAggregate(a, scope);
        };
    }

    private static BoundExpr bindLiteral(Literal l) {
        SqlType type = TypeRules.literal(l.value());
        // the parser stores every whole number as a Long
        Object value = type == SqlType.INT ? (Object) ((Long) l.value()).intValue() : l.value();
        return new BoundLiteral(value, type, type == SqlType.NULL);
    }

    private static BoundExpr bindBinary(Binary b, Scope scope) {
        BoundExpr left = bind(b.left(), scope);
        BoundExpr right = bind(b.right(), scope);
        BinaryOperator op = binaryOperator(b.op());
        SqlType type = TypeRules.binary(op, left.type(), right.type())
                .orElseThrow(() -> mismatch("%s can't be used with %s and %s"
                        .formatted(op, left.type(), right.type()), b.position()));
        return new BoundBinary(left, op, right, type, anyNullable(List.of(left, right)));
    }

    private static BoundExpr bindUnary(Unary u, Scope scope) {
        BoundExpr operand = bind(u.operand(), scope);
        UnaryOperator op = unaryOperator(u.op());
        SqlType type = TypeRules.unary(op, operand.type())
                .orElseThrow(() -> mismatch("%s can't be used with %s".formatted(op, operand.type()), u.position()));
        return new BoundUnary(op, operand, type, operand.nullable());
    }

    private static BoundExpr bindBetween(Between b, Scope scope) {
        BoundExpr value = bind(b.value(), scope);
        BoundExpr low = bind(b.low(), scope);
        BoundExpr high = bind(b.high(), scope);
        List<BoundExpr> all = List.of(value, low, high);
        requireComparable("BETWEEN", all, b.position());
        return new BoundBetween(value, low, high, SqlType.BOOLEAN, anyNullable(all));
    }

    private static BoundExpr bindIn(In in, Scope scope) {
        BoundExpr value = bind(in.value(), scope);
        List<BoundExpr> values = in.values().stream().map(item -> bind(item, scope)).toList();
        List<BoundExpr> all = Stream.concat(Stream.of(value), values.stream()).toList();
        requireComparable("IN", all, in.position());
        return new BoundIn(value, values, SqlType.BOOLEAN, anyNullable(all));
    }

    private static BoundExpr bindAggregate(Aggregate a, Scope scope) {
        AggregateFunction function = aggregateFunction(a.function());
        if (a.argument().isEmpty()) {
            return new BoundAggregate(function, Optional.empty(), SqlType.LONG, false);
        }
        Expr argument = a.argument().get();
        rejectAggregates(argument, ErrorCode.NESTED_AGGREGATE, "An aggregate can't contain another aggregate");
        BoundExpr bound = bind(argument, scope.insideAggregate());
        SqlType type = TypeRules.aggregate(function, bound.type())
                .orElseThrow(() -> mismatch("%s can't be used with %s".formatted(function, bound.type()),
                        a.position()));
        // a group with no values gives NULL, but COUNT gives 0
        return new BoundAggregate(function, Optional.of(bound), type, function != AggregateFunction.COUNT);
    }

    private static void rejectAggregates(Expr e, ErrorCode code, String problem) {
        Exprs.firstAggregate(e).ifPresent(aggregate -> {
            throw new SemanticException(code, problem, aggregate.position());
        });
    }

    private static void requireComparable(String operator, List<BoundExpr> operands, Position position) {
        List<SqlType> types = operands.stream().map(BoundExpr::type).toList();
        if (!TypeRules.comparable(types)) {
            throw mismatch("%s can't compare %s".formatted(operator, types), position);
        }
    }

    private static boolean anyNullable(List<BoundExpr> operands) {
        return operands.stream().anyMatch(BoundExpr::nullable);
    }

    private static SemanticException mismatch(String problem, Position position) {
        return new SemanticException(ErrorCode.TYPE_MISMATCH, problem, position);
    }

    private static BinaryOperator binaryOperator(TokenType op) {
        return switch (op) {
            case PLUS -> BinaryOperator.ADD;
            case MINUS -> BinaryOperator.SUBTRACT;
            case STAR -> BinaryOperator.MULTIPLY;
            case SLASH -> BinaryOperator.DIVIDE;
            case PERCENT -> BinaryOperator.MODULO;
            case EQUAL -> BinaryOperator.EQUAL;
            case NOT_EQUAL -> BinaryOperator.NOT_EQUAL;
            case LESS -> BinaryOperator.LESS;
            case LESS_EQUAL -> BinaryOperator.LESS_EQUAL;
            case GREATER -> BinaryOperator.GREATER;
            case GREATER_EQUAL -> BinaryOperator.GREATER_EQUAL;
            case LIKE -> BinaryOperator.LIKE;
            case AND -> BinaryOperator.AND;
            case OR -> BinaryOperator.OR;
            default -> throw new InvalidAstException("not a binary operator: " + op);
        };
    }

    private static UnaryOperator unaryOperator(TokenType op) {
        return switch (op) {
            case MINUS -> UnaryOperator.NEGATE;
            case NOT -> UnaryOperator.NOT;
            default -> throw new InvalidAstException("not a unary operator: " + op);
        };
    }

    private static AggregateFunction aggregateFunction(Aggregate.Function function) {
        return switch (function) {
            case COUNT -> AggregateFunction.COUNT;
            case SUM -> AggregateFunction.SUM;
            case AVG -> AggregateFunction.AVG;
            case MIN -> AggregateFunction.MIN;
            case MAX -> AggregateFunction.MAX;
        };
    }

    private static SortDirection direction(OrderItem.Direction direction) {
        return switch (direction) {
            case ASC -> SortDirection.ASC;
            case DESC -> SortDirection.DESC;
        };
    }
}
