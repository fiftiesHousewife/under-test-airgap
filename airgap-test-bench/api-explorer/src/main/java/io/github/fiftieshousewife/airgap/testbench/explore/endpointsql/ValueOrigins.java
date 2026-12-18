package io.github.fiftieshousewife.airgap.testbench.explore.endpointsql;

import io.github.fiftieshousewife.airgap.testbench.explore.record.Got;
import io.github.fiftieshousewife.airgap.testbench.explore.record.ReadValue;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.SqlNames;
import java.util.HashMap;
import java.util.Map;

// The value flow: each value the application read or had generated, kept across the run with where it came from, so
// a value bound later is traced to it. A value read again from the same column by a lookup a parameter drove is kept
// as that parameter's; a value that came from two places explains nothing.
final class ValueOrigins {

    private final Map<String, Origin> origins = new HashMap<>();

    // Notes a result's values: a generated key is in the table the insert wrote; a read value, in the column named
    void noted(final Got got, final String written, final String drivenBy) {
        for (final ReadValue each : got.getValues()) {
            if (each.getText() != null) {
                final String column = columnOf(got, each, written);
                noted(each.getText(), got.isGeneratedKeys() ? new Origin("generated key", column, null)
                        : new Origin("read", column, drivenBy));
            }
        }
    }

    // The column a result's value is in: a generated key's in the table the insert wrote, a read value's as named
    static String columnOf(final Got got, final ReadValue each, final String written) {
        final String column = SqlNames.plain(each.getColumn());
        return got.isGeneratedKeys() ? written + "." + column.substring(column.lastIndexOf('.') + 1) : column;
    }

    private void noted(final String value, final Origin origin) {
        origins.merge(value, origin, ValueOrigins::merged);
    }

    private static Origin merged(final Origin was, final Origin now) {
        if (!was.getKind().equals(now.getKind()) || !was.getColumn().equals(now.getColumn())) {
            return Origin.UNEXPLAINED;
        }
        return was.getField() == null ? now : was;
    }

    Origin of(final String value) {
        return origins.getOrDefault(value, Origin.UNEXPLAINED);
    }
}
