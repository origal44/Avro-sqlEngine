package com.avrosql.service;

// The only way the REST layer reaches the engine. Errors in the query are thrown unchecked.
@FunctionalInterface
public interface QueryService {

    QueryResult execute(String sql);
}
