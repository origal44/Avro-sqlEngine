package com.avrosql.validator;

import com.avrosql.exception.ErrorCode;
import com.avrosql.exception.QueryException;
import com.avrosql.parser.ast.Position;

public final class SemanticException extends QueryException {

    public SemanticException(ErrorCode code, String problem, Position position) {
        super(code, problem, position.line(), position.column());
    }
}
