package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

/**
 * A field of a create's body, from the API document: its type, its example, if any, the values it allows, if it
 * lists them, the limits its schema puts on its value, and whether it is required. The create's model holds these
 * with every other source's rules, and is what the explorer asks.
 */
@Value
@Builder
public class Field {

    String name;
    String type;
    String example;
    @Builder.Default
    List<String> allowed = Collections.emptyList();
    @Builder.Default
    Map<String, String> limits = Collections.emptyMap();
    boolean required;

    /**
     * @param fields a create's fields, by name
     * @param model the create's model before its first try
     * @return what each may be sent, as the log of sources writes it: its type and example, and the closed set, limits
     *     and whether it is required that the model decides
     */
    public static Map<String, Map<String, Object>> described(final Map<String, Field> fields,
            final CreateRequestRules model) {
        final Map<String, Map<String, Object>> described = new LinkedHashMap<>();
        fields.forEach((name, field) -> {
            final Map<String, Object> one = new LinkedHashMap<>();
            one.put("type", field.type);
            one.put("example", field.example);
            one.put("allowed", model.effectiveRule(FieldPath.of(name), RuleKind.ENUM, RequestValues.none())
                    .map(Rule::getValues)
                    .orElse(Collections.emptyList()));
            one.put("limits", Rule.limitsOf(model.effectiveRules(FieldPath.of(name), RequestValues.none())));
            one.put("required", model.effectiveRule(FieldPath.of(name), RuleKind.REQUIRED, RequestValues.none())
                    .isPresent());
            described.put(name, one);
        });
        return described;
    }

    /**
     * @param fields a create's fields
     * @return each one's type, by its name
     */
    public static Map<String, String> typesOf(final Collection<Field> fields) {
        final Map<String, String> types = new HashMap<>();
        fields.forEach(field -> types.put(field.getName(), field.getType()));
        return types;
    }

    /**
     * @param fields a body's fields
     * @return the examples two fields or more give
     */
    public static Set<String> sharedExamples(final Collection<Field> fields) {
        final Set<String> seen = new HashSet<>();
        return fields.stream()
                .map(Field::getExample)
                .filter(Objects::nonNull)
                .filter(example -> !seen.add(example))
                .collect(Collectors.toSet());
    }
}
