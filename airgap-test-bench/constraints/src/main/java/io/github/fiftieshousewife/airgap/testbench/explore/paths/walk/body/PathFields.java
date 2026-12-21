package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The body's fields a path and its conditions read, a path's identity, and the fields an edit changes
public final class PathFields {

    private PathFields() {
    }

    public static Set<String> fieldsIn(final Term e) {
        return e == null ? new HashSet<>() : e.fields();
    }

    // Whether the path's error is about the field: a whole word of its code, or text among its arguments
    public static boolean namesField(final PathTo q, final String f) {
        return Arrays.asList(Codes.render(q.getSite().getCode()).split("[^A-Za-z0-9_]+")).contains(f)
                || q.getSite().getArguments().stream()
                        .anyMatch(a -> a != null && a.text().contains("\"" + f + "\""));
    }

    public static String id(final PathTo p) {
        return p.getSite().getWhere() + "|" + p.getConditions();
    }

    public static Set<String> fields(final Condition c) {
        final Set<String> f = new TreeSet<>(fieldsIn(c.getLeft()));
        f.addAll(fieldsIn(c.getRight()));
        return f;
    }

    public static <Const, V> Map.Entry<Const, V> entry(final Const k, final V v) {
        return new AbstractMap.SimpleImmutableEntry<>(k, v);
    }

    public static List<String> fieldsRead(final PathTo q) {
        return q.getConditions().stream()
                .flatMap(c -> Stream.concat(fieldsIn(c.getLeft()).stream(), fieldsIn(c.getRight()).stream()))
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    public static Set<String> changedFields(final Map<String, Object> before, final Map<String, Object> after) {
        final Set<String> changed = new HashSet<>(before.keySet());
        changed.addAll(after.keySet());
        changed.removeIf(f -> Objects.equals(JsonWriting.of(before.get(f)), JsonWriting.of(after.get(f)))
                && before.containsKey(f) == after.containsKey(f));
        return changed;
    }
}
