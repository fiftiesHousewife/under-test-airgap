package io.github.fiftieshousewife.airgap.testbench.explore.nullkeys.fixture.allocation;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

// Takes an AllocationType by its place among the constants, the place read from the body, through a local, through a
// cast, and from a row of a query's results
public final class AllocationPlaces {

    private AllocationPlaces() {
    }

    public static AllocationType fromBody(final Map<String, Integer> body) {
        return AllocationType.values()[body.get("ruleIndex")];
    }

    public static AllocationType fromLocal(final Map<String, Integer> body) {
        final Integer at = body.get("localIndex");
        return AllocationType.values()[at];
    }

    public static AllocationType fromCast(final Map<String, Object> body) {
        return AllocationType.values()[(Integer) body.get("castIndex")];
    }

    public static AllocationType fromRow(final ResultSet row) throws SQLException {
        return AllocationType.values()[row.getInt("rowIndex")];
    }
}
