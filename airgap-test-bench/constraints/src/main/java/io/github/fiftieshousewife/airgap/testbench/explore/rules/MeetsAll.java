package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Verdict;
import java.util.List;

// Whether a value meets every rule a create's model decides for its field, the body holding it: not one of the values
// refused, inside the closed set, bounds and lengths, of the type, and matching the pattern. A rule about the field
// rather than its value, such as one that it is required or which table it refers to, is met by any value, as is a
// rule that can't be judged from the value alone. A rule under a condition is judged only while the body meets it
public final class MeetsAll {

    private final CreateRequestRules model;

    /** @param model a create's model */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The create's own model, read as its rules grow")
    public MeetsAll(final CreateRequestRules model) {
        this.model = model;
    }

    /**
     * @param path a field's whole path
     * @param value a value the field may be sent
     * @param chosen the values being chosen for the request, for rules that hold only under a condition
     * @return whether the value meets every rule decided for the field, with the request holding it
     */
    public boolean of(final FieldPath path, final String value, final RequestValues chosen) {
        final RequestValues holding = chosen.with(path, value);
        return model.effectiveRules(path, holding).stream().allMatch(rule -> meets(rule, holding));
    }

    /**
     * @param path a field's whole path
     * @param value a value the field may be sent
     * @param chosen the values being chosen for the request, for rules that hold only under a condition
     * @return whether the value meets every rule decided for the field from the firmest evidence held for it, which
     *     decides where no value meets the weaker sources' rules too
     */
    public boolean firmest(final FieldPath path, final String value, final RequestValues chosen) {
        final RequestValues holding = chosen.with(path, value);
        final List<Rule> deciding = model.effectiveRules(path, holding);
        final int firmest = deciding.stream().mapToInt(rule -> rule.getSource().firmness()).min().orElse(0);
        return deciding.stream()
                .filter(rule -> rule.getSource().firmness() == firmest)
                .allMatch(rule -> meets(rule, holding));
    }

    /**
     * @param rule a rule on one field, from any source, which names the field by its path
     * @param sent the values of a request, the field's among them
     * @return whether the field's value meets the rule; true for a rule about the field rather than its value, and
     *     for one that can't be judged from the value alone
     */
    public static boolean meets(final Rule rule, final RequestValues sent) {
        return !sent.has(rule.getFieldPath()) || (rule.is(RuleKind.PARSED_WITH)
                ? verdict(rule, sent) != Verdict.BREAKS : rule.behaviour().isMetBy(rule, sent));
    }

    /**
     * @param rule a rule on one field, which names it by its path
     * @return whether the values of a request meet the rule, by its kind, or for a date whether it parses as the other
     *     fields say (see DocumentedDates); unknown where that can't be told, as for a pattern or a field not sent
     */
    public static Verdict verdict(final Rule rule, final RequestValues sent) {
        if (!rule.is(RuleKind.PARSED_WITH)) {
            return rule.behaviour().verdict(rule, sent);
        }
        final String value = sent.valueOf(rule.getFieldPath()).orElse(null);
        return value == null || rule.getValues().isEmpty() ? Verdict.UNKNOWN
                : Verdict.of(DocumentedDates.parses(rule, value, sent));
    }
}
