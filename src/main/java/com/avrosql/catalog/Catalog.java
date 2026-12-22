package com.avrosql.catalog;

public interface Catalog {

    // throws CatalogException if there is no such table
    TableEntry getTable(String name);
}
