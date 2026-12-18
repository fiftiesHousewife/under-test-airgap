package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The rules a create's model held for each field a try sent, as the log of sources writes them: for each, its keyword,
 * its values, the evidence and where it was read, the condition it holds under, if any, and whether the value sent met
 * it; a field sent that the code doesn't take shows that rule unmet. A failed try's line shows which rule a value
 * broke; the next try's shows what the failure added.
 */
public final class RulesShown {

    private RulesShown() {
    }

    /**
     * @param model the create's model
     * @param sent the values a try sent
     * @return each field the model holds rules for, with them, by its path
     */
    public static Map<String, List<Map<String, Object>>> of(final CreateRequestRules model,
            final RequestValues sent) {
        final Map<String, List<Map<String, Object>>> shown = new LinkedHashMap<>();
        sent.paths().forEach(path -> {
            final List<Map<String, Object>> rules = model.effectiveRules(path, sent).stream()
                    .map(rule -> shown(rule, sent))
                    .collect(Collectors.toList());
            if (!rules.isEmpty()) {
                shown.put(path.getText(), rules);
            }
        });
        return shown;
    }

    private static Map<String, Object> shown(final Rule rule, final RequestValues sent) {
        final Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("keyword", rule.getKeyword());
        shown.put("values", rule.getValues());
        shown.put("source", rule.getSource().name());
        shown.put("read_at", rule.getReadAt());
        if (rule.getOnlyWhen() != null) {
            shown.put("only_when", rule.getOnlyWhen().shown());
        }
        shown.put("met", !rule.is(RuleKind.NOT_TAKEN) && MeetsAll.meets(rule, sent));
        return shown;
    }
}
