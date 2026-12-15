package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The model of one create's fields: every rule each source read for them, kept as it came. For a field and a
 * keyword, the rules from the firmest source not refuted decide; rules of equal rank are combined, closed sets
 * intersected and bounds the tighter one. A failure that contradicts a rule refutes it for this create, and the next
 * firmest decides.
 */
public final class CreateRules {

    private final List<Rule> rules = new ArrayList<>();
    private final Set<Rule> refuted = new HashSet<>();
    private final List<String> disagreements = new ArrayList<>();

    /** @param read rules read from one source; a rule already held is kept once */
    public void add(final Collection<Rule> read) {
        read.stream().filter(rule -> !rules.contains(rule)).forEach(rules::add);
    }

    /** @param rule a rule a failure contradicted */
    public void refute(final Rule rule) {
        refuted.add(rule);
    }

    /**
     * @param path a field's whole path
     * @param keyword a keyword, such as {@code enum}
     * @param body the body being chosen, for rules that hold only under a condition
     * @return the rule that decides, from the firmest source not refuted; none if no rule does
     */
    public Optional<Rule> decided(final String path, final String keyword, final Map<String, String> body) {
        final List<Rule> firmest = firmest(path, keyword, body);
        return firmest.isEmpty() ? Optional.empty() : Optional.of(Combined.of(firmest, disagreements));
    }

    /** @return each disagreement met while deciding, such as closed sets with no value in common */
    public List<String> conflicts() {
        return Collections.unmodifiableList(disagreements);
    }

    private List<Rule> firmest(final String path, final String keyword, final Map<String, String> body) {
        final List<Rule> live = rules.stream()
                .filter(rule -> rule.isOf(path, keyword) && !refuted.contains(rule) && rule.holdsFor(body))
                .collect(Collectors.toList());
        final int best = live.stream().mapToInt(rule -> rule.getEvidence().rank()).min().orElse(Integer.MAX_VALUE);
        return live.stream().filter(rule -> rule.getEvidence().rank() == best).collect(Collectors.toList());
    }
}
