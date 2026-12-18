package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fit;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fitted;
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

// The one source of the values a create sends its fields, behind BodyValues: each value meets every effective rule the
// create's model holds for its field, from whichever source each rule was read. The value proposed, such as a marker,
// an example or the run's date, is kept where it meets them all, so the SQL still shows where it went

final class FieldValues {

    private final CreateRequestRules model;
    private final MeetsAll meeting;
    private final Map<String, String> types;
    private final Map<FieldPath, Set<String>> sentByPath = new HashMap<>();

    FieldValues(final CreateRequestRules model, final Map<String, String> types) {
        this.model = model;
        this.meeting = new MeetsAll(model);
        this.types = new HashMap<>(types);
    }

    Optional<String> chosen(final FieldPath path, final String proposed, final RequestValues request) {
        return fitting(path, proposed, request).map(Fitted::getText);
    }

    // The value chosen, with how it was fitted; else, with no candidates, the one proposed though it breaks a rule
    Optional<Fitted> toSend(final FieldPath path, final String proposed, final RequestValues request) {
        final Optional<Fitted> chosen = fitting(path, proposed, request);
        if (chosen.isPresent() || !candidates(path, proposed, request).isEmpty()) {
            return chosen;
        }
        return Optional.ofNullable(proposed).map(value -> Fitted.of(value, Fit.UNMET));
    }

    private Optional<Fitted> fitting(final FieldPath path, final String proposed, final RequestValues request) {
        if (proposed != null && meeting.of(path, proposed, request)) {
            return Optional.of(Fitted.of(proposed, Fit.AS_PROPOSED));
        }
        final List<String> unsent = unsent(path, proposed, request);
        final Optional<String> candidate = first(unsent, value -> meeting.of(path, value, request));
        if (candidate.isPresent()) {
            return candidate.map(FieldValues::allowed);
        }
        final Optional<String> reshaped = Optional.ofNullable(proposed)
                .map(value -> reshaped(path, value, request))
                .filter(value -> meeting.of(path, value, request));
        return reshaped.isPresent() ? reshaped.map(value -> Fitted.of(value, Fit.RESHAPED))
                : first(unsent, value -> meeting.firmest(path, value, request)).map(FieldValues::allowed);
    }

    private static Fitted allowed(final String value) {
        return Fitted.of(value, Fit.ALLOWED_VALUE);
    }

    boolean meets(final FieldPath path, final String value, final RequestValues request) {
        return meeting.of(path, value, request);
    }

    void sent(final FieldPath path, final String value) {
        sentByPath.computeIfAbsent(path, ignored -> new LinkedHashSet<>()).add(value);
    }

    boolean hasCandidates(final FieldPath path, final RequestValues request) {
        return !candidates(path, null, request).isEmpty();
    }

    boolean isCandidate(final FieldPath path, final String value, final RequestValues request) {
        return candidates(path, value, request).contains(value);
    }

    boolean isKnownByTheCode(final FieldPath path, final String value, final RequestValues request) {
        return firm(path, RuleKind.ENUM, request).isPresent() || firm(path, RuleKind.EXAMPLES, request)
                .map(rule -> rule.getValues().contains(value))
                .orElse(true);
    }

    private Optional<Rule> firm(final FieldPath path, final RuleKind kind, final RequestValues request) {
        return model.effectiveRule(path, kind, request).filter(rule -> rule.getSource().firmness() == 0);
    }

    boolean wasSent(final FieldPath path, final String value) {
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

    private String reshaped(final FieldPath path, final String value, final RequestValues request) {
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
