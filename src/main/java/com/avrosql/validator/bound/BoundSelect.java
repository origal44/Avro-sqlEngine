package com.avrosql.validator.bound;

import com.avrosql.catalog.TableEntry;

import java.util.List;
import java.util.Optional;

// grouped with an empty groupBy means the whole table is one group.
// hiddenSortColumns are ORDER BY expressions that aren't in the output; drop them after sorting.
public record BoundSelect(TableEntry table, boolean distinct, Optional<BoundExpr> where, boolean grouped,
                          List<BoundExpr> groupBy, Optional<BoundExpr> having, List<OutputColumn> columns,
                          List<BoundOrderItem> orderBy, List<BoundExpr> hiddenSortColumns,
                          Optional<Long> limit, Optional<Long> offset) {

    public BoundSelect {
        groupBy = List.copyOf(groupBy);
        columns = List.copyOf(columns);
        orderBy = List.copyOf(orderBy);
        hiddenSortColumns = List.copyOf(hiddenSortColumns);
    }
}
