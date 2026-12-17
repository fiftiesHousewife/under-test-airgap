package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.MeetsAll;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The one source of the values a create sends its fields: each value meets every rule the create's model decides for
 * its field, under the body being chosen, from whichever source each rule was read. The value proposed, such as a
 * marker, an example or the run's date, is kept where it meets them all, so the SQL still shows where it went; else
 * the first of the field's candidates not yet sent that meets them all; else the value proposed fitted to the field's
 * bounds and lengths, if that meets them all. A field no value is known to meet is given none.
 */
public final class FieldValues {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");
    private final CreateRules model;
    private final MeetsAll meeting;
    private final Map<String, String> types;
    private final Map<String, Set<String>> sentByPath = new HashMap<>();

    /**
     * @param model the create's model, which every source adds its rules to
     * @param types each field's type, by its whole path, as the API document or the code declares it
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The create's own model, read as its rules grow")
    public FieldValues(final CreateRules model, final Map<String, String> types) {
        this.model = model;
        this.meeting = new MeetsAll(model);
        this.types = new HashMap<>(types);
    }

    /**
     * @param path a field's whole path
     * @param proposed the value the explorer would send it; null for none
     * @param body the body being chosen
     * @return the value to send the field: the one proposed if it meets every rule decided for it; else the first
     *     candidate not yet sent that does; else the one proposed, fitted to its bounds and lengths, if that does;
     *     else the first candidate meeting the rules from the firmest evidence; empty if none is known to
     */
    public Optional<String> chosen(final String path, final String proposed, final Map<String, String> body) {
        if (proposed != null && meeting.of(path, proposed, body)) {
            return Optional.of(proposed);
        }
        final Set<String> sent = sentByPath.getOrDefault(path, Collections.emptySet());
        final List<String> candidates = candidates(path, proposed, body).stream()
                .filter(value -> !sent.contains(value))
                .collect(Collectors.toList());
        final Optional<String> candidate = first(candidates, value -> meeting.of(path, value, body));
        if (candidate.isPresent()) {
            return candidate;
        }
        final Optional<String> fitted = Optional.ofNullable(proposed)
                .map(value -> fitted(path, value, body))
                .filter(value -> meeting.of(path, value, body));
        return fitted.isPresent() ? fitted : first(candidates, value -> meeting.firmest(path, value, body));
    }

    /**
     * @param path a field's whole path
     * @param proposed the value the explorer would send it
     * @param body the body being chosen
     * @return the value chosen (see {@link #chosen}); else, for a field with no candidates to choose from, the value
     *     proposed as it is, as no better one is known; empty once each candidate was sent
     */
    public Optional<String> sendable(final String path, final String proposed, final Map<String, String> body) {
        final Optional<String> chosen = chosen(path, proposed, body);
        if (chosen.isPresent() || !candidates(path, proposed, body).isEmpty()) {
            return chosen;
        }
        return Optional.ofNullable(proposed);
    }

    /**
     * @param path a field's whole path
     * @param value a value it may be sent
     * @param body the body being chosen
     * @return whether the value meets every rule decided for the field
     */
    public boolean meets(final String path, final String value, final Map<String, String> body) {
        return meeting.of(path, value, body);
    }

    /**
     * @param path a field's whole path
     * @param value a value a try sent it, so it isn't chosen from the candidates again
     */
    public void sent(final String path, final String value) {
        sentByPath.computeIfAbsent(path, ignored -> new LinkedHashSet<>()).add(value);
    }

    // The candidates for the field with the body holding the value proposed, as the next of a range follows it
    private List<String> candidates(final String path, final String proposed, final Map<String, String> body) {
        final Map<String, String> holding = new HashMap<>(body);
        if (proposed != null) {
            holding.put(path, proposed);
        }
        return model.candidates(path, holding);
    }

    private static Optional<String> first(final List<String> candidates, final Predicate<String> meets) {
        return candidates.stream().filter(meets).findFirst();
    }

    private String fitted(final String path, final String value, final Map<String, String> body) {
        final Map<String, String> limits = Optional.ofNullable(
                        model.limitsByPath(Collections.singleton(path), body).get(path))
                .map(Declared::getLimits)
                .orElse(Collections.emptyMap());
        final String type = Optional.ofNullable(types.get(path))
                .orElseGet(() -> NUMBER.matcher(value).matches() ? "number" : "string");
        return new AllowedValues(type, Collections.emptyList(), limits)
                .fitted(value)
                .orElse(value);
    }
}
