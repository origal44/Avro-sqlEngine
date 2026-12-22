package com.avrosql.service;

import com.avrosql.lexer.Lexer;

import java.util.Arrays;
import java.util.List;

// Stands in until the Parser and Executor are on this branch: real lexing, so real lexical errors, then fixed rows.
public final class StubQueryService implements QueryService {

    static final QueryResult SAMPLE = new QueryResult(
            List.of(new Column("name", "STRING", true)),
            List.of(List.of("Ori"), Arrays.asList((Object) null), List.of("")));

    @Override
    public QueryResult execute(String sql) {
        // New Lexer per call: it holds per-query state and requests run in parallel.
        new Lexer(sql).tokenize();
        return SAMPLE;
    }
}
