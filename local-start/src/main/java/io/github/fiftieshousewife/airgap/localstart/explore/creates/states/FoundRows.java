package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The rows a try's SQL found, and a column of one of them set
final class FoundRows {

    private final ConditionRows rows;

    FoundRows(final ConditionRows rows) {
        this.rows = rows;
    }

    // The rows of the table the try read
    static List<Lookup> of(final List<Lookup> reads, final String table) {
        return reads.stream().filter(read -> LookupConditions.plain(read.getTable())
                .equals(LookupConditions.plain(table))).collect(Collectors.toList());
    }

    // The last row found whose column hasn't been set yet, marked as set in done
    static Optional<Lookup> notYetSet(final List<Lookup> found, final String column, final Set<String> done) {
        for (int at = found.size() - 1; at >= 0; at--) {
            final Lookup row = found.get(at);
            if (done.add(String.format(Locale.ROOT, "%s %s %s", row.getTable(), column, row.getValue()))) {
                return Optional.of(row);
            }
        }
        return Optional.empty();
    }

    // The row the lookup found, by its own conditions and the value it was looked up by, its column set to the value,
    // or to its filler given none; false if the database refused the change, or the table isn't in the schema
    boolean set(final Lookup row, final String column, final String value) {
        return set(where(row, Collections.emptyMap()), column, value);
    }

    // The row's column set to its filler, only where it is NULL: a value it holds is kept
    boolean fill(final Lookup row, final String column) {
        return set(where(row, Collections.singletonMap(column, null)), column, null);
    }

    private static RowConditions where(final Lookup row, final Map<String, String> also) {
        final RowConditions found = row.getConditions();
        final Map<String, String> own = new LinkedHashMap<>(found.getOwn());
        own.put(found.getLookedUpBy(), row.getValue());
        own.putAll(also);
        return RowConditions.builder().table(found.getTable()).own(own).joined(found.getJoined()).build();
    }

    private boolean set(final RowConditions where, final String column, final String value) {
        try {
            return rows.set(where, column, value) > 0;
        } catch (SQLException | IllegalArgumentException refused) {
            return false;
        }
    }
}
