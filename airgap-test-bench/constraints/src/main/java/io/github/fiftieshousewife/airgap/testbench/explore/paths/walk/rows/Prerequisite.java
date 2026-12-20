package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

// A row the body refers to by one of its fields, which must exist before the request can succeed: the table it is in,
// its entity, and the state the request's checks need it in, as the methods they call and, where those compare a
// field with a constant, the columns and their values
@Value
@Builder(toBuilder = true)
public class Prerequisite {
    String field;
    String entity;
    String table;
    List<String> state;
    Map<String, Object> columns;

    /** @return the row as the report's JSON line holds it */
    public Map<String, Object> asJson() {
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("field", field);
        out.put("table", table);
        out.put("entity", entity);
        out.put("state", state);
        out.put("columns", columns);
        return out;
    }
}
