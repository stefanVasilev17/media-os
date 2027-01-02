package com.architecturalthinking.mediaos.remotion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ordered {@code where} conditions whose values are always bound, never concatenated. */
final class SqlConditions {
    private final List<String> clauses = new ArrayList<>();
    private final Map<String, Object> values = new LinkedHashMap<>();

    /** Adds a constant condition without values. */
    SqlConditions require(String clause) {
        clauses.add(clause);
        return this;
    }

    /** Adds {@code expression = value}. */
    SqlConditions equal(String expression, Object value) {
        String name = "v" + values.size();
        values.put(name, value);
        clauses.add(expression + "=:" + name);
        return this;
    }

    /** Adds {@code alias.input_props->>'key' = value}. */
    SqlConditions property(String alias, String key, String value) {
        return equal(alias + ".input_props->>'" + key + "'", value);
    }

    SqlConditions requireAll(List<String> constantClauses) {
        clauses.addAll(constantClauses);
        return this;
    }

    String sql() {
        return String.join("\n   and ", clauses);
    }

    Map<String, Object> values() {
        return values;
    }
}
