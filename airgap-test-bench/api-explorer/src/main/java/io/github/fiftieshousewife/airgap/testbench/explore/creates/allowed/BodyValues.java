package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * What a create's body may hold: each field's type, which its markers are made for, and the values that meet the
 * rules the create's model holds for it, which every value a try sends goes through, each kept as sent once the body
 * holds it. A value meets a field's rules where it meets every effective rule the model holds for the field, with the
 * body being chosen holding it.
 */
public final class BodyValues {

    private final Map<String, String> types;
    private final FieldValues values;

    private BodyValues(final Map<String, String> types, final FieldValues values) {
        this.types = new HashMap<>(types);
        this.values = values;
    }

    /**
     * @param types each field's type, by its name
     * @param model the create's model
     * @return the values a body of those fields may hold under the model's rules
     */
    public static BodyValues of(final Map<String, String> types, final CreateRequestRules model) {
        return new BodyValues(types, new FieldValues(model, types));
    }

    /**
     * @param field a field's name
     * @return its type, as the document or the code declares it
     */
    public String typeOf(final String field) {
        return types.get(field);
    }

    /**
     * @param field a field's name
     * @param value the value the explorer would send it
     * @param body the body being chosen
     * @return the value chosen (see {@link #chosen}); else, for a field with no candidates to choose from, the value
     *     proposed as it is, as no better one is known; empty once each candidate was sent. Not yet kept as sent
     */
    public Optional<String> sendable(final String field, final String value, final Map<String, String> body) {
        return values.sendable(FieldPath.of(field), value, RequestValues.of(body));
    }

    /**
     * @param field a field's name
     * @param proposed the value the explorer would send it
     * @param body the body being chosen
     * @return the value to send the field: the one proposed if it meets its rules; else the first candidate not yet
     *     sent that does; else the one proposed, fitted to its bounds and lengths, if that does; else the first
     *     candidate meeting the rules from the firmest source; empty if none is known to
     */
    public Optional<String> chosen(final String field, final String proposed, final Map<String, String> body) {
        return values.chosen(FieldPath.of(field), proposed, RequestValues.of(body));
    }

    /** @return the field's effective rule of the kind, with the body being chosen (see CreateRequestRules) */
    public Optional<Rule> effectiveRule(final String field, final RuleKind kind, final Map<String, String> body) {
        return model().effectiveRule(FieldPath.of(field), kind, RequestValues.of(body));
    }

    /** @return the create's model, which every source adds its rules to */
    public CreateRequestRules model() {
        return values.rules();
    }

    /** @return whether the model holds values to choose from for the field, with the body being chosen */
    public boolean hasCandidates(final String field, final Map<String, String> body) {
        return values.hasCandidates(FieldPath.of(field), RequestValues.of(body));
    }

    /**
     * @param field a field's name
     * @param value a value it holds
     * @param body the body being chosen
     * @return whether the value is among those the code shows it knows for the field, where it shows any
     */
    public boolean isKnownByTheCode(final String field, final String value, final Map<String, String> body) {
        return values.isKnownByTheCode(FieldPath.of(field), value, RequestValues.of(body));
    }

    /**
     * @param field a field's name
     * @param value a value it may be sent
     * @param body the body being chosen
     * @return whether the model holds the value among the field's candidates
     */
    public boolean isCandidate(final String field, final String value, final Map<String, String> body) {
        return values.isCandidate(FieldPath.of(field), value, RequestValues.of(body));
    }

    /** @return whether a try sent the field the value */
    public boolean wasSent(final String field, final String value) {
        return values.wasSent(FieldPath.of(field), value);
    }

    /**
     * @param field a field's name
     * @param value a value it may be sent
     * @param body the body being chosen
     * @return whether the value meets every effective rule of the field
     */
    public boolean meets(final String field, final String value, final Map<String, String> body) {
        return values.meets(FieldPath.of(field), value, RequestValues.of(body));
    }

    /**
     * @param field a field's name
     * @param value a value a try sent it, so it isn't chosen from the candidates again
     */
    public void sent(final String field, final String value) {
        values.sent(FieldPath.of(field), value);
    }

    /**
     * @param field a field's name
     * @param value the value put in the body for it, and kept as sent, so it isn't chosen from the candidates again
     * @param body the body being sent
     */
    public void send(final String field, final String value, final Map<String, String> body) {
        body.put(field, value);
        values.sent(FieldPath.of(field), value);
    }

    /**
     * @param body the body being chosen
     * @return for each field held equal to another the body sends, the other field's value
     */
    public Map<String, String> equalled(final Map<String, String> body) {
        final Map<String, String> equal = new LinkedHashMap<>();
        final RequestValues chosen = RequestValues.of(body);
        model().effectiveRules(RuleKind.SAME_AS, chosen).forEach((field, rule) -> chosen
                .valueOf(FieldPath.of(rule.getValues().get(0)))
                .ifPresent(value -> equal.put(field.getText(), value)));
        return equal;
    }
}
