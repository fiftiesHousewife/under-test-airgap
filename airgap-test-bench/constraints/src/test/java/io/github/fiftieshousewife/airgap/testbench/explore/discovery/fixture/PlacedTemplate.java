package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class PlacedTemplate {

    private final Map<String, Object> settings = new HashMap<>();

    public enum Entity {
        CLIENT,
        LOAN
    }

    public String create(final Map<String, Object> body) {
        return Entity.values()[(Integer) body.get("entity")].name();
    }

    public String fromRow(final ResultSet row) throws SQLException {
        return Entity.values()[row.getInt("kind")].name();
    }

    public String fromSettings() {
        return Entity.values()[(Integer) settings.get("mode")].name();
    }

    public String fromHelper(final ResultSet row) throws SQLException {
        return Entity.values()[integerOf(row, "status")].name();
    }

    private static int integerOf(final ResultSet row, final String column) throws SQLException {
        return row.getInt(column);
    }
}
