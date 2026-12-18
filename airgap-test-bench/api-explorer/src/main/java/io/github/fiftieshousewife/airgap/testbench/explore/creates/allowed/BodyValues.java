package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * What a create's body may hold: each field's type, which its markers are made for, and the values that meet the
 * rules the create's model holds for it (see {@link FieldValues}), which every value a try sends goes through, each
 * kept as sent once the body holds it.
 */
public final class BodyValues {

    private final Map<String, AllowedValues> types;
    private final FieldValues values;

    BodyValues(final Map<String, AllowedValues> types, final FieldValues values) {
        this.types = new HashMap<>(types);
        this.values = values;
    }

    /**
     * @param types each field's type, by its name
     * @param model the create's model
     * @return the values a body of those fields may hold under the model's rules
     */
    public static BodyValues of(final Map<String, String> types, final CreateRules model) {
        final Map<String, AllowedValues> allowed = new HashMap<>();
        types.forEach((name, type) -> allowed.put(name, AllowedValues.any(type)));
        return new BodyValues(allowed, new FieldValues(model, types));
    }

    /**
     * @param field a field's name
     * @return its type, as the document or the code declares it
     */
    public String typeOf(final String field) {
        return types.getOrDefault(field, AllowedValues.any(null)).getType();
    }

    /**
     * @param field a field's name
     * @param value the value the explorer would send it
     * @param body the body being chosen
     * @return the value to send it (see {@link FieldValues#sendable}), not yet kept as sent
     */
    public Optional<String> fitted(final String field, final String value, final Map<String, String> body) {
        return values.sendable(field, value, body);
    }

    /**
     * @param field a field's name
     * @param proposed the value the explorer would send it
     * @param body the body being chosen
     * @return the value meeting every rule for it (see {@link FieldValues#chosen}); empty if none is known to
     */
    public Optional<String> chosen(final String field, final String proposed, final Map<String, String> body) {
        return values.chosen(field, proposed, body);
    }

    /** @return the create's model, which every source adds its rules to */
    public CreateRules model() {
        return values.rules();
    }

    /**
     * @param field a field's name
     * @param body the body being chosen
     * @return whether the model holds values to choose from for the field
     */
    public boolean hasCandidates(final String field, final Map<String, String> body) {
        return values.hasCandidates(field, body);
    }

    /**
     * @param field a field's name
     * @param value a value it holds
     * @param body the body being chosen
     * @return whether the value is among those the code shows it knows for the field, where it shows any
     */
    public boolean isKnownByTheCode(final String field, final String value, final Map<String, String> body) {
        return values.isKnownByTheCode(field, value, body);
    }

    /**
     * @param field a field's name
     * @param value a value it may be sent
     * @param body the body being chosen
     * @return whether the model holds the value among the field's candidates
     */
    public boolean isCandidate(final String field, final String value, final Map<String, String> body) {
        return values.isCandidate(field, value, body);
    }

    /**
     * @param field a field's name
     * @param value a value it may be sent again
     * @return whether a try sent the field the value
     */
    public boolean wasSent(final String field, final String value) {
        return values.wasSent(field, value);
    }

    /**
     * @param field a field's name
     * @param value a value it may be sent
     * @param body the body being chosen
     * @return whether the value meets every rule decided for the field
     */
    public boolean meets(final String field, final String value, final Map<String, String> body) {
        return values.meets(field, value, body);
    }

    /**
     * @param field a field's name
     * @param value a value a try sent it, so it isn't chosen from the candidates again
     */
    public void sent(final String field, final String value) {
        values.sent(field, value);
    }

    /**
     * @param field a field's name
     * @param value the value put in the body for it, and kept as sent, so it isn't chosen from the candidates again
     * @param body the body being sent
     */
    public void send(final String field, final String value, final Map<String, String> body) {
        body.put(field, value);
        values.sent(field, value);
    }

    /**
     * @param body the body being chosen
     * @return for each field held equal to another the body sends, the other field's value
     */
    public Map<String, String> equalled(final Map<String, String> body) {
        final Map<String, String> equal = new LinkedHashMap<>();
        body.keySet().forEach(field -> model().decided(field, Kinds.SAME_AS, body)
                .map(rule -> body.get(rule.getValues().get(0)))
                .ifPresent(value -> equal.put(field, value)));
        return equal;
    }
}
