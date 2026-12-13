package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.record.BoundValue;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader.Recorded;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Reads the record lines one request caused into its endpoint's mapping. Only a unique value marker the explorer sent
// maps a parameter: an ordinary value such as 1 may as well be the logged-in user's id or role. A value bound to a
// placeholder is mapped to the parameter whose marker explains it by the best rule, if just one does; else traced to
// where it came from, a read that a parameter's marker drove mapping that parameter to the column too. A query that
// found no row is kept with the parameters whose values it was given, and so is each field sent a value it found no row
// for by a column the field is mapped to; as are the keys inserts generated. A parameter mapped to a foreign key's
// column is looked up by the column the key refers to; one sent a value the key refused is kept, and a failed
// statement's values are not rows' values, and whether one broke a unique key is kept. Runs and results are matched by
// thread and SQL.
final class RequestReading {

    private final Map<String, String> sent;
    private final Endpoint into;
    private final EndpointSqlMapping run;
    private final Map<String, Ran> lastRan = new HashMap<>();
    private final Map<String, List<String>> fieldsGiven = new HashMap<>();
    private final Set<String> notFound = new LinkedHashSet<>();
    private final Set<String> refusedFields = new LinkedHashSet<>();
    private final Set<String> generated = new LinkedHashSet<>();
    private boolean uniqueKeyBroken;

    RequestReading(final Map<String, String> sent, final Endpoint into, final EndpointSqlMapping run) {
        this.sent = sent;
        this.into = into;
        this.run = run;
    }

    void read(final List<Recorded> lines) {
        into.counted();
        for (final Recorded each : lines) {
            if (each instanceof Ran) {
                uniqueKeyBroken = uniqueKeyBroken || ((Ran) each).isUniqueKeyBroken();
                ran((Ran) each);
            } else {
                got((Got) each);
            }
        }
    }

    private void ran(final Ran ran) {
        lastRan.put(key(ran), ran);
        fieldsGiven.put(key(ran), new ArrayList<>());
        if (ran.isChanging()) {
            run.columns().written(ran.getSql()).ifPresent(into::wrote);
        }
        for (final BoundValue each : ran.getBound()) {
            final Optional<Column> column = run.columns().of(ran.getSql(), each.getPosition());
            if (column.isPresent() && each.getText() != null) {
                boundIn(ran, column.get(), each.getText());
            }
        }
    }

    private void boundIn(final Ran ran, final Column column, final String value) {
        if (ran.getFailed() == 0) {
            run.rows().inserted(ran.getThread(), column, value);
        }
        bound(key(ran), column, value);
        refused(ran, column, value);
    }

    // The fields sent a value a foreign key's column refused as referring to no row: its marker, or mapped to the key
    private void refused(final Ran ran, final Column column, final String value) {
        if (ran.isKeyRefused()) {
            run.schema().referredBy(column.getName()).ifPresent(referred -> refusedFields.addAll(sentLookedUp(value,
                    new Column(referred, "=", "select"), fieldsGiven.get(key(ran)))));
        }
    }

    private void bound(final String key, final Column column, final String value) {
        final Map<String, Rule> fields = Rule.explainingAny(sent, value);
        if (fields.size() == 1) {
            final Map.Entry<String, Rule> field = fields.entrySet().iterator().next();
            into.linked(new ParameterColumn(field.getKey(), column, field.getValue().named()));
            run.schema().referredBy(column.getName()).ifPresent(referred -> into.linked(new ParameterColumn(
                    field.getKey(), new Column(referred, "=", "select"), "foreign key of " + column.getName())));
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

    private void got(final Got got) {
        final String key = key(got);
        final List<String> given = fieldsGiven.getOrDefault(key, new ArrayList<>());
        final String written = run.columns().written(got.getSql()).orElse("");
        run.rows().keysIn(got, written).forEach(generated::add);
        run.origins().noted(got, written, given.size() == 1 ? given.get(0) : null);
        run.rows().noted(got, written);
        final Ran ran = lastRan.get(key);
        if (got.isEmpty() && ran != null && !got.isGeneratedKeys()) {
            foundNoRow(ran, given);
        }
    }

    private void foundNoRow(final Ran ran, final List<String> given) {
        into.foundNoRow(run.columns().lookup(ran, given));
        ran.getBound().forEach(each -> run.columns().of(ran.getSql(), each.getPosition())
                .ifPresent(column -> notFound.addAll(sentLookedUp(each.getText(), column, given))));
    }

    // The fields sent the value that a lookup by the column was given: those whose marker it is, or mapped to it
    private Set<String> sentLookedUp(final String value, final Column column, final List<String> given) {
        return sent.entrySet().stream().filter(field -> field.getValue().equals(value))
                .map(Map.Entry::getKey).filter(name -> given.contains(name)
                        || into.lookedUpBy(name).contains(column.getName()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    LastRequest shown() {
        return LastRequest.builder().notFound(Collections.unmodifiableSet(notFound))
                .keysRefused(Collections.unmodifiableSet(refusedFields))
                .generated(Collections.unmodifiableSet(generated)).uniqueKeyBroken(uniqueKeyBroken).build();
    }

    private static String key(final Recorded line) {
        return line.getThread() + "\n" + line.getSql();
    }
}
