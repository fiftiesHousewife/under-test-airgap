package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The model of one create's fields: every rule each source read for them. What one source reads of one field's keyword
 * over several tries is one rule, its values joined, as each try shows part of the same set. For a field and a
 * keyword, the rules from the firmest source not refuted decide; rules of equal rank are combined, closed sets
 * intersected, bounds the tighter one and values to try joined. Where the sources that state rules disagree (see
 * {@link Conflict}) and a value can meet them all, they decide together, the tightest bound or the shared values; a
 * failure that contradicts a rule refutes it for this create, and the next firmest decides.
 */
public final class CreateRules {

    private static final List<String> NOT_LIMITS = Arrays.asList("enum", "examples", "required", "not",
            "references");
    private final List<Rule> rules = new ArrayList<>();
    private final Set<List<Object>> refuted = new HashSet<>();
    private final Map<List<Object>, Resolution> settled = new HashMap<>();

    /** @param read rules read from one source, each joined to the rule its source read before, if any */
    public void add(final Collection<Rule> read) {
        read.forEach(this::joined);
    }

    /** @param rule a rule a failure contradicted */
    public void refute(final Rule rule) {
        refuted.add(key(rule));
    }

    /**
     * @param path a field's whole path
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the values to send the field: the closed set that decides, then the values to try, each once
     */
    public List<String> candidates(final String path, final Map<String, String> body) {
        final Set<String> values = new LinkedHashSet<>();
        decided(path, "enum", body).ifPresent(rule -> values.addAll(rule.getValues()));
        decided(path, "examples", body).ifPresent(rule -> values.addAll(rule.getValues()));
        return new ArrayList<>(values);
    }

    /**
     * @param path a field's whole path
     * @param keyword a keyword, such as {@code enum}
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the rule that decides, from the firmest source not refuted; none if no rule does
     */
    public Optional<Rule> decided(final String path, final String keyword, final Map<String, String> body) {
        final List<Rule> firmest = firmest(path, keyword, body);
        return firmest.isEmpty() ? Optional.empty() : Optional.of(Combined.of(firmest));
    }

    /**
     * @return each conflict among the sources that state the fields' rules, the database schema, the Java classes, the
     *     SQL and the code's comparisons, and the API document, the stricter rule first (see {@link Conflict})
     */
    public List<Conflict> conflicts() {
        return Conflicts.of(rules).stream()
                .map(conflict -> conflict.toBuilder()
                        .resolution(settled.getOrDefault(key(conflict), Resolution.OPEN))
                        .build())
                .collect(Collectors.toList());
    }

    /** @param body the body of a success, which settles each conflict not settled yet (see {@link Resolution}) */
    public void settle(final Map<String, String> body) {
        Conflicts.of(rules).stream()
                .filter(conflict -> Conflicts.settled(conflict, body) != Resolution.OPEN)
                .forEach(conflict -> settled.putIfAbsent(key(conflict), Conflicts.settled(conflict, body)));
    }

    /**
     * @param paths the create's fields' whole paths
     * @param body the body being chosen
     * @return the values to send each field that has any (see {@link #candidates}), by its path
     */
    public Map<String, List<String>> candidatesByPath(final Collection<String> paths, final Map<String, String> body) {
        final Map<String, List<String>> byPath = new LinkedHashMap<>();
        paths.forEach(path -> {
            final List<String> values = candidates(path, body);
            if (!values.isEmpty()) {
                byPath.put(path, values);
            }
        });
        return byPath;
    }

    /**
     * @param paths the create's fields' whole paths
     * @param body the body being chosen
     * @return the limits that decide each field's value, such as {@code maxLength} or {@code minimum}, by its path,
     *     for each field that has any
     */
    public Map<String, Declared> limitsByPath(final Collection<String> paths, final Map<String, String> body) {
        final Map<String, Declared> byPath = new LinkedHashMap<>();
        paths.forEach(path -> {
            final Map<String, String> limits = new LinkedHashMap<>();
            rules.stream().filter(rule -> rule.getPath().equals(path) && !NOT_LIMITS.contains(rule.getKeyword()))
                    .map(Rule::getKeyword).distinct().forEach(keyword -> decided(path, keyword, body)
                            .filter(rule -> !rule.getValues().isEmpty())
                            .ifPresent(rule -> limits.put(keyword, rule.getValues().get(0))));
            if (!limits.isEmpty()) {
                byPath.put(path, new Declared(false, limits, Collections.emptyList()));
            }
        });
        return byPath;
    }

    private void joined(final Rule rule) {
        for (int each = 0; each < rules.size(); each++) {
            if (key(rules.get(each)).equals(key(rule))) {
                final Set<String> values = new LinkedHashSet<>(rules.get(each).getValues());
                values.addAll(rule.getValues());
                rules.set(each, rules.get(each).toBuilder().clearValues().values(values).build());
                return;
            }
        }
        rules.add(rule);
    }

    // A rule's field, keyword, source and condition: what stays the same as its values grow
    private static List<Object> key(final Rule rule) {
        return Arrays.asList(rule.getPath(), rule.getKeyword(), rule.getEvidence(), rule.getWhen());
    }

    private List<Rule> firmest(final String path, final String keyword, final Map<String, String> body) {
        return MeetBoth.deciding(rules.stream()
                .filter(rule -> rule.isOf(path, keyword) && !refuted.contains(key(rule)) && rule.holdsFor(body))
                .collect(Collectors.toList()));
    }

    private static List<Object> key(final Conflict conflict) {
        return Arrays.asList(conflict.getPath(), conflict.getKeyword(), conflict.getStricter().getEvidence(),
                conflict.getLooser().getEvidence());
    }
}
