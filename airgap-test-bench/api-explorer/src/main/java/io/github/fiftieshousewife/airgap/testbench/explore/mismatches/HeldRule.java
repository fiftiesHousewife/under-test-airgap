package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

// A rule a create's model decided for a field when a try was sent, as the try's rules line in explore-sources.jsonl
// shows it (see RulesShown), with whether the value sent met it
@Value
@Builder
class HeldRule {

    String keyword;
    List<String> values;
    String evidence;
    String where;
    boolean met;

    static HeldRule of(final Map<?, ?> rule) {
        return HeldRule.builder()
                .keyword(Values.text(rule, "keyword", ""))
                .values(Values.texts(rule, "values"))
                .evidence(Values.text(rule, "evidence", ""))
                .where(Values.text(rule, "where", ""))
                .met(Boolean.TRUE.equals(rule.get("met")))
                .build();
    }

    // Whether the value broke it; a field the code doesn't take is shown unmet, but that's whether to send the
    // field, not which value
    boolean isBroken() {
        return !met && !RuleKind.NOT_TAKEN.keyword().equals(keyword);
    }

    Map<String, Object> shown() {
        final Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("keyword", keyword);
        shown.put("values", values);
        shown.put("evidence", evidence);
        shown.put("where", where);
        return shown;
    }
}
