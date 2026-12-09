package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

// Reads the record lines one request caused into its endpoint's mapping. Only a unique value marker the explorer sent
// maps a parameter: an ordinary value such as 1 may as well be the logged-in user's id or role. A value bound to a
// placeholder is mapped to the parameter whose marker explains it by the best rule, if just one does; else traced to
// where it came from, a read that a parameter's marker drove mapping that parameter to the column too. A query that
// found no row is kept with the parameters whose values it was given. Runs and results are matched by thread and SQL.
final class RequestReading {

    private final Map<String, String> sent;
    private final Endpoint into;
    private final EndpointSqlMapping run;
    private final Map<String, Ran> lastRan = new HashMap<>();
    private final Map<String, List<String>> fieldsGiven = new HashMap<>();

    RequestReading(final Map<String, String> sent, final Endpoint into, final EndpointSqlMapping run) {
        this.sent = sent;
        this.into = into;
        this.run = run;
    }

    void read(final List<Recorded> lines) {
        into.counted();
        for (final Recorded each : lines) {
            if (each instanceof Ran) {
                ran((Ran) each);
            } else {
                got((Got) each);
            }
        }
    }

    private void ran(final Ran ran) {
        lastRan.put(key(ran), ran);
        fieldsGiven.put(key(ran), new ArrayList<>());
        run.columns().written(ran.getSql()).ifPresent(into::wrote);
        for (final BoundValue each : ran.getBound()) {
            final Optional<Column> column = run.columns().of(ran.getSql(), each.getPosition());
            if (column.isPresent() && each.getText() != null) {
                run.rows().inserted(column.get(), each.getText());
                bound(key(ran), column.get(), each.getText());
            }
        }
    }

    private void bound(final String key, final Column column, final String value) {
        final Map<String, Rule> fields = explaining(value);
        if (fields.size() == 1) {
            final Map.Entry<String, Rule> field = fields.entrySet().iterator().next();
            into.linked(new ParameterColumn(field.getKey(), column, field.getValue().named()));
            fieldsGiven.get(key).add(field.getKey());
        } else if (fields.isEmpty()) {
            traced(key, column, run.origins().of(value));
        } else {
            into.explainedByMany(column, fields.keySet());
        }
    }

    private void traced(final String key, final Column column, final Origin origin) {
        if (origin.getField() == null || !UniqueValueMarkers.isMarker(sent.get(origin.getField()))) {
            into.tracedTo(column, origin);
            return;
        }
        into.linked(new ParameterColumn(origin.getField(), column, "looked up in " + origin.getColumn()));
        fieldsGiven.get(key).add(origin.getField());
    }

    // The parameters whose unique value marker explains the bound value by the best rule any of them matches
    private Map<String, Rule> explaining(final String value) {
        final Map<String, Rule> matched = new TreeMap<>();
        sent.entrySet().stream().filter(field -> UniqueValueMarkers.isMarker(field.getValue())).forEach(field -> Rule
                .explaining(field.getValue(), value).ifPresent(rule -> matched.put(field.getKey(), rule)));
        final Optional<Rule> best = matched.values().stream().min(Comparator.naturalOrder());
        matched.values().removeIf(rule -> !rule.equals(best.orElse(rule)));
        return matched;
    }

    private void got(final Got got) {
        final String key = key(got);
        final List<String> given = fieldsGiven.getOrDefault(key, new ArrayList<>());
        final String written = run.columns().written(got.getSql()).orElse("");
        run.origins().noted(got, written, given.size() == 1 ? given.get(0) : null);
        run.rows().noted(got, written);
        final Ran ran = lastRan.get(key);
        if (got.isEmpty() && ran != null && !got.isGeneratedKeys()) {
            into.foundNoRow(run.columns().lookup(ran, given));
        }
    }

    private static String key(final Recorded line) {
        return line.getThread() + "\n" + line.getSql();
    }
}
