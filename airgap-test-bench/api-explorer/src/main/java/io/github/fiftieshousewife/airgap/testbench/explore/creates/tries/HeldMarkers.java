package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.PlacedFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

// The markers a create's body holds, by field, and the fields whose markers a lookup showed are checked as unique; and
// the field each lookup's place reads, learned from a lookup of a marker only one field held (see PlacedFields). A
// small number the tries choose in place of a marker the application rejected is one no other field holds, so a lookup
// by it still shows the one field it followed
final class HeldMarkers {

    private static final Pattern NUMBER = Pattern.compile("\\d{1,9}");
    private static final int MOST_STEPS = 9;

    private final Map<String, String> held = new HashMap<>();
    private final Set<String> unique = new HashSet<>();
    private final Map<String, String> released = new HashMap<>();
    private final PlacedFields places = new PlacedFields();

    // The number, else the next one no other field of the body holds, at most nine on; a value not a number as it is
    static String unheld(final String field, final String value, final Map<String, String> body) {
        if (!NUMBER.matcher(value).matches()) {
            return value;
        }
        long number = Long.parseLong(value);
        for (int step = 0; step < MOST_STEPS && isHeld(field, String.valueOf(number), body); step++) {
            number++;
        }
        return String.valueOf(number);
    }

    private static boolean isHeld(final String field, final String value, final Map<String, String> body) {
        return body.entrySet().stream().anyMatch(each -> !each.getKey().equals(field) && value.equals(each.getValue()));
    }

    // The field a lookup's place was tied to, if it still holds the value looked up; a lookup of a marker one field
    // held ties its place to that field
    Optional<String> fieldAt(final Lookup lookup, final Map<String, String> body) {
        final Optional<String> placed = places.fieldOf(lookup.getPlace())
                .filter(field -> lookup.getValue().equals(body.get(field)));
        final List<String> holders = holding(lookup.getValue());
        if (!placed.isPresent() && lookup.getPlace() != null && holders.size() == 1) {
            places.tie(lookup.getPlace(), holders.get(0));
        }
        return placed;
    }

    void hold(final String field, final String marker) {
        held.put(field, marker);
    }

    void release(final String field) {
        held.remove(field);
        released.remove(field);
    }

    // The field left out: its marker, if it held one, kept to hold again if the field comes back (see holdAgain)
    void keep(final String field) {
        Optional.ofNullable(held.remove(field)).ifPresent(marker -> released.put(field, marker));
    }

    // Whether the field held a marker when it was left out
    boolean wasKept(final String field) {
        return released.containsKey(field);
    }

    // A field whose value came back: its marker, if it held one when released, held again
    void holdAgain(final String field) {
        Optional.ofNullable(released.remove(field)).ifPresent(marker -> held.put(field, marker));
    }

    // A field whose marker a lookup checked was unique: kept when the fields not shown to work are left out
    void keepUnique(final String field) {
        unique.add(field);
    }

    // The markers held that no lookup has confirmed: all but those a lookup showed are checked as unique
    Map<String, String> unconfirmed() {
        final Map<String, String> unconfirmed = new HashMap<>(held);
        unique.forEach(unconfirmed::remove);
        return unconfirmed;
    }

    List<String> holding(final String value) {
        final List<String> holding = new ArrayList<>();
        held.forEach((field, marker) -> {
            if (marker.equals(value)) {
                holding.add(field);
            }
        });
        return holding;
    }

    // The fields whose markers aren't kept as unique, nor required, no longer held
    Set<String> releaseUnconfirmed(final Predicate<String> required) {
        final Set<String> unconfirmed = new HashSet<>(unconfirmed().keySet());
        unconfirmed.removeIf(required);
        unconfirmed.forEach(this::keep);
        return unconfirmed;
    }
}
