package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.SentFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

// The edits that might repair a path taken: for each field its conditions read, leaving it out, or setting it to a
// value the conditions, the rows, the enums and the dates they compare with suggest
final class Edits {

    final EditValues values;
    private final Solve s;

    Edits(final Solve s) {
        this.s = s;
        this.values = new EditValues(s);
    }

    // A leave-out that breaks a path holding only while other fields are sent, widened to leave those out too, as a
    // rule that one field needs another sent is met by leaving out both
    Optional<Map.Entry<String, Map<String, Object>>> alsoLeavingOut(final Map.Entry<String, Map<String, Object>> edit,
            final PathTo broken) {
        final List<String> sent = broken.getConditions()
                .stream()
                .map(SentFields::of)
                .filter(f -> f != null && s.bodyEdits.has(f))
                .distinct()
                .collect(Collectors.toList());
        if (!edit.getKey().startsWith("leave out ") || sent.isEmpty()) {
            return Optional.empty();
        }
        final Map<String, Object> edited = s.body;
        try {
            sent.forEach(f -> s.body = s.bodyEdits.with(f, null, true));
            return Optional.of(new AbstractMap.SimpleEntry<>(
                    edit.getKey() + " and leave out " + String.join(", ", sent), s.body));
        } finally {
            s.body = edited;
        }
    }

    Map<String, Map<String, Object>> candidates(final PathTo p) {
        final Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        for (final Condition c : p.getConditions()) {
            if (EachKeys.readsKeys(c)) {
                keysOut(c, out);
            } else if (holds(s.evaluating.eval(c))) {
                PathFields.fields(c)
                        .stream()
                        .filter(field -> !field.contains("?"))
                        .forEach(field -> forField(c, field, out));
            }
        }
        return out;
    }

    // For the walk to a return: each edit to the body that may make a gate's condition hold, by what it does, the gate
    // judged in the loops' passes given
    @SuppressWarnings("unchecked")
    Map<String, Map<String, Object>> toHold(final Map<String, Object> on, final Condition c, final Rounds rounds) {
        return s.evaluating.on(on, () -> (Map<String, Map<String, Object>>) s.merges.members.items.within(rounds,
                () -> toHold(c)));
    }

    private Map<String, Map<String, Object>> toHold(final Condition c) {
        final Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        keysHeld(c).forEach(key -> out.put("leave out " + key, s.bodyEdits.with(key, null, true)));
        PathFields.fields(c)
                .stream()
                .filter(field -> !field.contains("?"))
                .forEach(field -> {
                    forField(c, field, out);
                    listEdits(field, out);
                });
        return out;
    }

    // The body's keys the condition reads that the loops over them hold on their passes
    private List<String> keysHeld(final Condition c) {
        return EachKeys.bodyKeys(c)
                .map(s.evaluating::eval)
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(s.body::containsKey)
                .collect(Collectors.toList());
    }

    // A member left out of a list's item, and the list emptied
    private void listEdits(final String field, final Map<String, Map<String, Object>> out) {
        if (field.contains("[].") && s.bodyEdits.has(field)) {
            out.put("leave out " + field, s.bodyEdits.with(field, null, true));
        }
        if (s.bodyEdits.has(field) && s.bodyEdits.sameKind(field, new ArrayList<>())) {
            out.put("set " + field + " = []", s.bodyEdits.with(field, new ArrayList<>(), false));
        }
    }

    void keysOut(final Condition c, final Map<String, Map<String, Object>> out) {
        final List<String> holding = new ArrayList<>();
        for (final String k : s.body.keySet()) {
            s.key = k;
            if (Boolean.TRUE.equals(s.evaluating.eval(c))) {
                holding.add(k);
            }
            s.key = null;
        }
        if (holding.size() == s.body.size() || holding.isEmpty()) {
            return;
        }
        final Map<String, Object> copy = new LinkedHashMap<>(s.body);
        holding.forEach(copy::remove);
        out.put("leave out unsupported " + holding, copy);
    }

    private static boolean holds(final Object v) {
        return Boolean.TRUE.equals(v) || v == Solve.THROWS;
    }

    // Leaving out the field, or the list it is an item of, and setting it to each value of its kind
    private void forField(final Condition c, final String field, final Map<String, Map<String, Object>> out) {
        leaveOut(field, out);
        values.of(c, field)
                .stream()
                .filter(v -> s.bodyEdits.sameKind(field, v))
                .forEach(v -> out.put("set " + field + " = " + JsonWriting.of(v), s.bodyEdits.with(field, v, false)));
    }

    // Leaving out the field, or the list at the top of the body it is an item of
    private void leaveOut(final String field, final Map<String, Map<String, Object>> out) {
        final String whole = field.contains("[]") ? field.substring(0, field.indexOf("[]")) : field;
        final boolean nested = field.contains("[]") && whole.contains(".");
        if (!nested && s.bodyEdits.has(whole)) {
            out.put("leave out " + whole, s.bodyEdits.with(whole, null, true));
        }
    }
}
