package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.HashMap;
import java.util.Map;

// The value flow: each value the application read or had generated, kept across the run with where it came from, so
// a value bound later is traced to it. A value that came from two places explains nothing.
final class ValueOrigins {

    private final Map<String, Origin> origins = new HashMap<>();

    // Notes a result's values: a generated key is in the table the insert wrote; a read value, in the column named
    void noted(final Got got, final String written, final String drivenBy) {
        for (final ReadValue each : got.getValues()) {
            if (each.getText() != null) {
                final String column = PlaceholderColumns.plain(each.getColumn());
                final String key = written + "." + column.substring(column.lastIndexOf('.') + 1);
                noted(each.getText(), got.isGeneratedKeys() ? new Origin("generated key", key, null)
                        : new Origin("read", column, drivenBy));
            }
        }
    }

    private void noted(final String value, final Origin origin) {
        origins.merge(value, origin, (was, now) -> was.equals(now) ? was : Origin.UNEXPLAINED);
    }

    Origin of(final String value) {
        return origins.getOrDefault(value, Origin.UNEXPLAINED);
    }
}
