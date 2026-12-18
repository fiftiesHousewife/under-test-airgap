package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The model of one create's fields: every rule each source read for them. What one source reads of one field's keyword
 * over several tries is one rule, its values joined, as each try shows part of the same set. For a field and a keyword,
 * the rules from the firmest source decide; rules of equal rank are combined, closed sets intersected, bounds the
 * tighter one and values to try joined. Where the sources that state rules disagree (see {@link Conflict}) and a value
 * can meet them all, they decide together, the tightest bound or the shared values. A failure never removes a rule.
 * A rule of the kind {@link Kinds#NOT_TAKEN} holds that the application doesn't take the field at all; one whose
 * keyword is {@code not} holds values it refuses, as in JSON Schema.
 */
public final class CreateRules {

    private final RuleIndex rules = new RuleIndex();
    private int changes;
    private final Map<List<Object>, Resolution> settled = new HashMap<>();

    /** @param read rules read from one source, each joined to the one it read before; anything new is a version */
    public void add(final Collection<Rule> read) {
        if (read.stream().filter(rule -> SameAsHeld.isNew(rule, rules)).filter(rules::join).count() > 0) {
            changes++;
        }
    }

    /** @return the version of the rules: 0 before any was added, one more for each addition that changed them */
    public int version() {
        return changes;
    }

    /**
     * @param path a field's whole path
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the values to send the field: the other field's value where it must equal one, then its closed set and
     *     its values to try, leaving out each value refused (see Candidates)
     */
    public List<String> candidates(final String path, final Map<String, String> body) {
        return SameAsHeld.first(decided(path, Kinds.SAME_AS, body), body, new Candidates(
                decided(path, Kinds.ENUM, body), decided(path, Kinds.NOT, body))
                .with(decided(path, Kinds.EXAMPLES, body), body.get(path)));
    }

    /**
     * @param path a field's whole path
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the rule that decides each keyword the field has rules for, in the order the keywords were first read
     */
    public List<Rule> deciding(final String path, final Map<String, String> body) {
        return rules.keywords(path).stream()
                .map(keyword -> decided(path, keyword, body))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    /**
     * @param path a field's whole path
     * @param keyword a keyword, such as {@code enum}
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the rule that decides, from the firmest source; none if no rule does, and no values to try
     *     for a field whose value refers to a table's rows, as they come from that table
     */
    public Optional<Rule> decided(final String path, final String keyword, final Map<String, String> body) {
        return Kinds.EXAMPLES.keyword().equals(keyword) && !holding(path, Kinds.REFERENCES.keyword(), body).isEmpty()
                ? Optional.empty() : Deciding.of(holding(path, keyword, body));
    }

    /** The rule of a kind that decides: see {@link #decided(String, String, Map)}. */
    public Optional<Rule> decided(final String path, final Kinds kind, final Map<String, String> body) {
        return decided(path, kind.keyword(), body);
    }

    /**
     * @return each conflict among the sources that state the fields' rules, the database schema, the Java classes, the
     *     SQL and the code's comparisons, and the API document, the stricter rule first (see {@link Conflict})
     */
    public List<Conflict> conflicts() {
        return Conflicts.of(rules.all()).stream()
                .map(conflict -> conflict.toBuilder()
                        .resolution(settled.getOrDefault(key(conflict), Resolution.OPEN))
                        .build())
                .collect(Collectors.toList());
    }

    /** @param body the body of a success, which settles each conflict not settled yet (see {@link Resolution}) */
    public void settle(final Map<String, String> body) {
        Conflicts.of(rules.all()).stream()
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
            rules.keywords(path).stream().filter(keyword -> Kinds.of(keyword).kind().isLimit())
                    .forEach(keyword -> decided(path, keyword, body)
                            .filter(rule -> !rule.getValues().isEmpty())
                            .ifPresent(rule -> limits.put(keyword, rule.getValues().get(0))));
            if (!limits.isEmpty()) {
                byPath.put(path, new Declared(false, limits, Collections.emptyList()));
            }
        });
        return byPath;
    }

    private List<Rule> holding(final String path, final String keyword, final Map<String, String> body) {
        return rules.of(path, keyword).stream()
                .filter(rule -> rule.holdsFor(body))
                .collect(Collectors.toList());
    }

    private static List<Object> key(final Conflict conflict) {
        return Arrays.asList(conflict.getPath(), conflict.getKeyword(), conflict.getStricter().getEvidence(),
                conflict.getLooser().getEvidence());
    }
}
