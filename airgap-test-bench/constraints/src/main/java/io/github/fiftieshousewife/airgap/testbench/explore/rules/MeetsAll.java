package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

// Whether a value meets every rule a create's model decides for its field, the body holding it: not one of the values
// refused, inside the closed set, bounds and lengths, of the type, and matching the pattern. A rule about the field
// rather than its value, such as one that it is required or which table it refers to, is met by any value, as is a
// rule that can't be judged from the value alone. A rule under a condition is judged only while the body meets it
public final class MeetsAll {

    private static final List<String> ABOUT_THE_FIELD = Arrays.asList("examples", "required", CreateRules.NOT_TAKEN,
            "references");

    private final CreateRules model;

    /** @param model a create's model */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The create's own model, read as its rules grow")
    public MeetsAll(final CreateRules model) {
        this.model = model;
    }

    /**
     * @param path a field's whole path
     * @param value a value the field may be sent
     * @param body the body being chosen, for rules that hold only under a condition
     * @return whether the value meets every rule decided for the field, with the body holding it
     */
    public boolean of(final String path, final String value, final Map<String, String> body) {
        final Map<String, String> holding = new HashMap<>(body);
        holding.put(path, value);
        return model.deciding(path, holding).stream().allMatch(rule -> meets(rule, holding));
    }

    /**
     * @param path a field's whole path
     * @param value a value the field may be sent
     * @param body the body being chosen, for rules that hold only under a condition
     * @return whether the value meets every rule decided for the field from the firmest evidence held for it, which
     *     decides where no value meets the weaker sources' rules too
     */
    public boolean firmest(final String path, final String value, final Map<String, String> body) {
        final Map<String, String> holding = new HashMap<>(body);
        holding.put(path, value);
        final List<Rule> deciding = model.deciding(path, holding);
        final int firmest = deciding.stream().mapToInt(rule -> rule.getEvidence().rank()).min().orElse(0);
        return deciding.stream()
                .filter(rule -> rule.getEvidence().rank() == firmest)
                .allMatch(rule -> meets(rule, holding));
    }

    /**
     * @param rule a rule on one field, from any source, which names the field by its path
     * @param body a body, holding the field's value
     * @return whether the field's value meets the rule; true for a rule about the field rather than its value, and
     *     for one that can't be judged from the value alone
     */
    public static boolean meets(final Rule rule, final Map<String, String> body) {
        final String value = body.get(rule.getPath());
        if (ABOUT_THE_FIELD.contains(rule.getKeyword()) || value == null) {
            return true;
        }
        if ("not".equals(rule.getKeyword())) {
            return !rule.getValues().contains(value);
        }
        if ("pattern".equals(rule.getKeyword())) {
            return matches(rule, value);
        }
        return Meets.of(rule, body).orElse(true);
    }

    private static boolean matches(final Rule rule, final String value) {
        try {
            return rule.getValues().isEmpty() || Pattern.compile(rule.getValues().get(0)).matcher(value).find();
        } catch (PatternSyntaxException unreadable) {
            return true;
        }
    }
}
