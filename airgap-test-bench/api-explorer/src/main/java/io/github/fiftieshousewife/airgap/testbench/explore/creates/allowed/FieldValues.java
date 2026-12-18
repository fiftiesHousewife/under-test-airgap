package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.MeetsAll;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The one source of the values a create sends its fields: each value meets every rule the create's model decides for
 * its field, under the body being chosen, from whichever source each rule was read. The value proposed, such as a
 * marker, an example or the run's date, is kept where it meets them all, so the SQL still shows where it went; else
 * the first of the field's candidates not yet sent that meets them all; else the value proposed fitted to the field's
 * bounds and lengths, if that meets them all. A field no value is known to meet is given none.
 */
public final class FieldValues {

    private final CreateRequestRules model;
    private final MeetsAll meeting;
    private final Map<String, String> types;
    private final Map<FieldPath, Set<String>> sentByPath = new HashMap<>();

    /**
     * @param model the create's model, which every source adds its rules to
     * @param types each field's type, by its whole path, as the API document or the code declares it
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The create's own model, read as its rules grow")
    public FieldValues(final CreateRequestRules model, final Map<String, String> types) {
        this.model = model;
        this.meeting = new MeetsAll(model);
        this.types = new HashMap<>(types);
    }

    /**
     * @param path a field's whole path
     * @param proposed the value the explorer would send it; null for none
     * @param request the values being chosen
     * @return the value to send the field: the one proposed if it meets every rule decided for it; else the first
     *     candidate not yet sent that does; else the one proposed, fitted to its bounds and lengths, if that does;
     *     else the first candidate meeting the rules from the firmest evidence; empty if none is known to
     */
    public Optional<String> chosen(final FieldPath path, final String proposed, final RequestValues request) {
        if (proposed != null && meeting.of(path, proposed, request)) {
            return Optional.of(proposed);
        }
        final List<String> unsent = unsent(path, proposed, request);
        final Optional<String> candidate = first(unsent, value -> meeting.of(path, value, request));
        if (candidate.isPresent()) {
            return candidate;
        }
        final Optional<String> fitted = Optional.ofNullable(proposed)
                .map(value -> fitted(path, value, request))
                .filter(value -> meeting.of(path, value, request));
        return fitted.isPresent() ? fitted : first(unsent, value -> meeting.firmest(path, value, request));
    }

    /**
     * @param path a field's whole path
     * @param proposed the value the explorer would send it
     * @param request the values being chosen
     * @return the value chosen (see {@link #chosen}); else, for a field with no candidates to choose from, the value
     *     proposed as it is, as no better one is known; empty once each candidate was sent
     */
    public Optional<String> sendable(final FieldPath path, final String proposed, final RequestValues request) {
        final Optional<String> chosen = chosen(path, proposed, request);
        if (chosen.isPresent() || !candidates(path, proposed, request).isEmpty()) {
            return chosen;
        }
        return Optional.ofNullable(proposed);
    }

    /** @return whether the value meets every rule decided for the field, with the request holding it */
    public boolean meets(final FieldPath path, final String value, final RequestValues request) {
        return meeting.of(path, value, request);
    }

    /** @param path a field's whole path @param value a value a try sent it, so it isn't chosen again */
    public void sent(final FieldPath path, final String value) {
        sentByPath.computeIfAbsent(path, ignored -> new LinkedHashSet<>()).add(value);
    }

    /** @return whether the model holds values for the field that its type takes */
    public boolean hasCandidates(final FieldPath path, final RequestValues request) {
        return !candidates(path, null, request).isEmpty();
    }

    /** @return whether the model holds the value among the field's candidates */
    public boolean isCandidate(final FieldPath path, final String value, final RequestValues request) {
        return candidates(path, value, request).contains(value);
    }

    /** @return whether firm evidence holds the value for the field, where it holds any */
    public boolean isKnownByTheCode(final FieldPath path, final String value, final RequestValues request) {
        return firm(path, RuleKind.ENUM, request).isPresent() || firm(path, RuleKind.EXAMPLES, request)
                .map(rule -> rule.getValues().contains(value))
                .orElse(true);
    }

    private Optional<Rule> firm(final FieldPath path, final RuleKind kind, final RequestValues request) {
        return model.effectiveRule(path, kind, request).filter(rule -> rule.getSource().firmness() == 0);
    }

    /** @return whether a try sent the field the value */
    public boolean wasSent(final FieldPath path, final String value) {
        return sentByPath.getOrDefault(path, Collections.emptySet()).contains(value);
    }

    CreateRequestRules rules() {
        return model;
    }

    // The candidates for the field with the request holding the value proposed, as the next of a range follows it, of
    // those its type takes (see TakenByType)
    private List<String> candidates(final FieldPath path, final String proposed, final RequestValues request) {
        final RequestValues holding = proposed == null ? request : request.with(path, proposed);
        final String type = types.getOrDefault(path.getText(), "");
        return model.candidates(path, holding).stream()
                .filter(value -> TakenByType.takes(type, value))
                .collect(Collectors.toList());
    }

    private String fitted(final FieldPath path, final String value, final RequestValues request) {
        return AllowedValues.fittedTo(types.get(path.getText()), Rule.limitsOf(model.effectiveRules(path, request)),
                value);
    }

    private List<String> unsent(final FieldPath path, final String proposed, final RequestValues request) {
        final Set<String> sent = sentByPath.getOrDefault(path, Collections.emptySet());
        return candidates(path, proposed, request).stream()
                .filter(value -> !sent.contains(value))
                .collect(Collectors.toList());
    }

    private static Optional<String> first(final List<String> values, final Predicate<String> meets) {
        return values.stream().filter(meets).findFirst();
    }
}
