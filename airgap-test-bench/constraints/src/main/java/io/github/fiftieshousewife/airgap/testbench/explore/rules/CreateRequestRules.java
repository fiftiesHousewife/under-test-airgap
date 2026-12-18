package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Collection;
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
 * A rule of the kind {@link RuleKind#NOT_TAKEN} holds that the application doesn't take the field at all; one whose
 * keyword is {@code not} holds values it refuses, as in JSON Schema.
 */
public final class CreateRequestRules {

    private final RuleIndex rules = new RuleIndex();
    private final RuleIndex toTry = new RuleIndex();
    private int changes;

    /**
     * @param read rules read from one source, each joined to the one it read before; a rule or a value new to the
     *     rules makes a version. Values to try ({@code examples}) are kept apart: they choose values, never judge one
     */
    public void add(final Collection<Rule> read) {
        read.stream().filter(rule -> rule.is(RuleKind.EXAMPLES)).forEach(toTry::join);
        if (read.stream().filter(rule -> !rule.is(RuleKind.EXAMPLES) && SameAsHeld.isNew(rule, rules))
                .filter(rules::join).count() > 0) {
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
        return SameAsHeld.first(effectiveRule(path, RuleKind.SAME_AS, body), body, new Candidates(
                effectiveRule(path, RuleKind.ENUM, body), effectiveRule(path, RuleKind.NOT, body))
                .with(effectiveRule(path, RuleKind.EXAMPLES, body), body.get(path)));
    }

    /**
     * @param path a field's whole path
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the effective rule of each kind the field has rules of, in the order the kinds were first read
     */
    public List<Rule> effectiveRules(final String path, final Map<String, String> body) {
        return rules.keywords(path).stream()
                .map(keyword -> effectiveRule(path, keyword, body))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    /**
     * @param path a field's whole path
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the effective rule of that kind: the one rule that applies once every source's rules are combined, the
     *     firmest first; none if no rule applies, and no values to try for a field whose value refers to a table's
     *     rows, as they come from that table
     */
    public Optional<Rule> effectiveRule(final String path, final RuleKind kind, final Map<String, String> body) {
        return effectiveRule(path, kind.keyword(), body);
    }

    private Optional<Rule> effectiveRule(final String path, final String keyword, final Map<String, String> body) {
        return RuleKind.EXAMPLES.keyword().equals(keyword)
                && !holding(path, RuleKind.REFERENCES.keyword(), body).isEmpty()
                ? Optional.empty() : EffectiveRule.of(holding(path, keyword, body));
    }

    /**
     * @param successes the bodies of the create's successes, in the order sent
     * @return each conflict among the sources that state the fields' rules, the database schema, the Java classes, the
     *     SQL and the code's comparisons, and the API document, the stricter rule first (see {@link Conflict}), each
     *     settled by the first success that shows which rule held (see {@link Resolution})
     */
    public List<Conflict> conflicts(final List<Map<String, String>> successes) {
        return Conflicts.of(rules.all()).stream()
                .map(conflict -> conflict.toBuilder().resolution(Conflicts.settled(conflict, successes)).build())
                .collect(Collectors.toList());
    }

    private List<Rule> holding(final String path, final String keyword, final Map<String, String> body) {
        return (RuleKind.EXAMPLES.keyword().equals(keyword) ? toTry : rules).of(path, keyword).stream()
                .filter(rule -> rule.appliesTo(body))
                .collect(Collectors.toList());
    }
}
