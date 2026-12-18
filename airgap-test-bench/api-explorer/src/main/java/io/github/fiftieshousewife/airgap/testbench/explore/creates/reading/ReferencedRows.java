package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The rows the code looks fields' values up in, as lookups that found nothing: a field the bytecode shows refers to a
// table's rows (see LookupRules), sent a value no row gave it that no lookup of the try read from that table, gets a
// row of the table or asks for one to be made, as a marker an INSERT's foreign key refused does (see MissingParents).
// The application may stop at the first row it misses, so this finds the rest a try didn't reach. A value more than one
// field sent is passed over, since a lookup is tied to its field by its value; and a try that ended in a server error
// gets none, as the last lookup the application made is read for its cause
final class ReferencedRows {

    private static final List<String> FROM_ROWS = Arrays.asList("row", "fresh row");

    private ReferencedRows() {
    }

    // The rows the code looks up that the try didn't reach, and those two ids sent must be related by (RelatedRows)
    static List<Lookup> of(final CreateRules model, final TryOutcome read, final CreateTries tries) {
        final Map<String, String> body = tries.body();
        final List<Lookup> lookups = referenced(model, read, notFromRows(body, tries.sources(body)));
        lookups.addAll(RelatedRows.of(model, read, body));
        return lookups;
    }

    // sent: the fields a try sent no row's value, as notFromRows gives them
    static List<Lookup> referenced(final CreateRules model, final TryOutcome read, final Map<String, String> sent) {
        final List<Lookup> lookups = new ArrayList<>();
        if (read.getStatus() / 100 == 5) {
            return lookups;
        }
        sent.forEach((path, value) -> referred(model, path, sent)
                .filter(table -> Collections.frequency(sent.values(), value) == 1 && !isRead(read, table, value))
                .ifPresent(column -> lookups.add(missing(column, value))));
        return lookups;
    }

    static Map<String, String> notFromRows(final Map<String, String> body, final Map<String, String> sources) {
        final Map<String, String> sent = new LinkedHashMap<>();
        body.forEach((path, value) -> {
            if (value != null && !FROM_ROWS.contains(sources.get(path))) {
                sent.put(path, value);
            }
        });
        return sent;
    }

    // The table and key column, as table.column, a bytecode rule refers the field to
    private static Optional<String> referred(final CreateRules model, final String path,
            final Map<String, String> body) {
        return model.decided(path, Kinds.REFERENCES, body)
                .filter(rule -> rule.getEvidence() == Evidence.BYTECODE)
                .map(Rule::getValues)
                .filter(values -> !values.isEmpty())
                .map(values -> values.get(0))
                .filter(column -> column.indexOf('.') > 0);
    }

    private static boolean isRead(final TryOutcome read, final String column, final String value) {
        final String table = LookupConditions.plain(column.substring(0, column.indexOf('.')));
        return read.getLookups().stream()
                .anyMatch(lookup -> value.equals(lookup.getValue()) && lookup.getTable() != null
                        && table.equals(LookupConditions.plain(lookup.getTable())));
    }

    private static Lookup missing(final String column, final String value) {
        final int dot = column.indexOf('.');
        final String table = LookupConditions.plain(column.substring(0, dot));
        final String key = column.substring(dot + 1);
        return Lookup.builder().table(table).column(key).value(value).found(false).referred(true)
                .conditions(RowConditions.builder().table(table).lookedUpBy(key).build()).build();
    }
}
