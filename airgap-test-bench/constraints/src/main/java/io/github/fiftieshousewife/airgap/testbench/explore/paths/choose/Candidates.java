package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.BodyDates;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The edits tried for a path that fires: for each field its conditions read, the field left out, or set to each value
// the conditions suggest (the constants they compare with and one either side, each text and each item of a set they
// hold, an empty object or array where the field must be one), what a row the chain made holds under the field's
// name, and a few plain values
final class Candidates {

    private static final List<Object> PLAIN = Arrays.asList(0L, 1L, 2L, 3L, 4L, true, false, "x");
    private final Judge judge;

    Candidates(final Judge judge) {
        this.judge = judge;
    }

    Map<String, Object> of(final PathTo path, final Object body) {
        final Map<String, Object> edits = new LinkedHashMap<>();
        for (final FieldPath field : fieldsOf(path)) {
            edits.put(String.format(Locale.ROOT, "leave out %s", field), Bodies.without(body, field));
            for (final Object value : sendable(field, valuesFor(path, field, body), body)) {
                edits.putIfAbsent(String.format(Locale.ROOT, "set %s = %s", field, shown(value)),
                        Bodies.with(body, field, value));
            }
        }
        return edits;
    }

    // Each value as it is sent, a date in the body's format, if the field may be sent its kind (see FieldKinds)
    private List<Object> sendable(final FieldPath field, final List<Object> values, final Object body) {
        final List<Object> sendable = new ArrayList<>();
        for (final Object each : values) {
            final Object value = each instanceof LocalDate ? BodyDates.written((LocalDate) each, body) : each;
            if (judge.getKinds().allows(field, value)) {
                sendable.add(value);
            }
        }
        return sendable;
    }

    private static Set<FieldPath> fieldsOf(final PathTo path) {
        final Set<FieldPath> fields = new LinkedHashSet<>();
        for (final Condition condition : path.getConditions()) {
            Parts.of(condition).forEach(part -> FieldPath.of(part).filter(field -> !field.isTop()).ifPresent(
                    fields::add));
        }
        return fields;
    }

    private List<Object> valuesFor(final PathTo path, final FieldPath field, final Object body) {
        final Set<Object> values = new LinkedHashSet<>();
        for (final Condition condition : path.getConditions()) {
            Parts.of(condition).forEach(part -> values.addAll(Suggested.by(part, field)));
            Parts.of(condition).forEach(part -> values.addAll(idsFor(part, field)));
            values.addAll(new OtherSide(judge.of(body)).values(condition, field));
            kindOf(condition, field).ifPresent(values::add);
        }
        values.addAll(judge.getRows().named(field.last()));
        values.addAll(PLAIN);
        return new ArrayList<>(values);
    }

    // The ids the chain made, for a field read as the id of a row
    private List<Object> idsFor(final Expression part, final FieldPath field) {
        if (!(part instanceof CallOf) || ((CallOf) part).getArguments().isEmpty()) {
            return Collections.emptyList();
        }
        final boolean readsField = FieldPath.of(((CallOf) part).getArguments().get(0))
                .filter(field::equals)
                .isPresent();
        return readsField ? judge.getRows().idsReadBy((CallOf) part) : Collections.emptyList();
    }

    // An empty object or array for a field a condition holds is not one
    private static Optional<Object> kindOf(final Condition condition, final FieldPath field) {
        final boolean isField = FieldPath.of(condition.getLeft()).filter(field::equals).isPresent();
        if (!"is not".equals(condition.getOperator()) || !isField) {
            return Optional.empty();
        }
        return Suggested.ofKind(String.valueOf(Suggested.held(condition.getRight())));
    }

    private static String shown(final Object value) {
        return value instanceof String ? String.format(Locale.ROOT, "\"%s\"", value) : String.valueOf(value);
    }
}
