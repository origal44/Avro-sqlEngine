package com.avrosql.catalog;

import com.avrosql.exception.ErrorCode;
import com.avrosql.exception.QueryException;

public final class CatalogException extends QueryException {

    // the Catalog gets only a table name, so it can't know the position
    public CatalogException(ErrorCode code, String problem) {
        super(code, problem, 0, 0);
    }
}
