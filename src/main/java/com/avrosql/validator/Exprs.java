package com.avrosql.validator;

import com.avrosql.parser.ast.Aggregate;
import com.avrosql.parser.ast.Between;
import com.avrosql.parser.ast.Binary;
import com.avrosql.parser.ast.ColumnRef;
import com.avrosql.parser.ast.Expr;
import com.avrosql.parser.ast.In;
import com.avrosql.parser.ast.IsNull;
import com.avrosql.parser.ast.Literal;
import com.avrosql.parser.ast.Unary;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

// Walks over the AST that don't bind anything.
final class Exprs {

    private Exprs() {
    }

    static List<Expr> children(Expr e) {
        return switch (e) {
            case ColumnRef c -> List.of();
            case Literal l -> List.of();
            case Binary b -> List.of(b.left(), b.right());
            case Unary u -> List.of(u.operand());
            case IsNull n -> List.of(n.operand());
            case Between b -> List.of(b.value(), b.low(), b.high());
            case In in -> {
                List<Expr> all = new ArrayList<>(List.of(in.value()));
                all.addAll(in.values());
                yield all;
            }
            case Aggregate a -> a.argument().map(List::of).orElse(List.of());
        };
    }

    // the leftmost, outermost one
    static Optional<Aggregate> firstAggregate(Expr e) {
        if (e instanceof Aggregate a) {
            return Optional.of(a);
        }
        return children(e).stream().flatMap(child -> firstAggregate(child).stream()).findFirst();
    }

    // Without positions and letter case, so equals() finds a GROUP BY key when SELECT repeats it.
    static Expr normalized(Expr e) {
        return switch (e) {
            case ColumnRef c -> new ColumnRef(c.name().toLowerCase(Locale.ROOT));
            case Literal l -> new Literal(l.value());
            case Binary b -> new Binary(normalized(b.left()), b.op(), normalized(b.right()));
            case Unary u -> new Unary(u.op(), normalized(u.operand()));
            case IsNull n -> new IsNull(normalized(n.operand()));
            case Between b -> new Between(normalized(b.value()), normalized(b.low()), normalized(b.high()));
            case In in -> new In(normalized(in.value()), in.values().stream().map(Exprs::normalized).toList());
            case Aggregate a -> new Aggregate(a.function(), a.argument().map(Exprs::normalized));
        };
    }
}
