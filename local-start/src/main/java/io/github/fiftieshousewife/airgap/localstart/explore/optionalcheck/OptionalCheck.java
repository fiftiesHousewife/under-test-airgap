package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One route's check of the fields it was found to need that its API document marks optional: those a 400 named as
 * missing, and those a binary chop found. Each is checked once, when the route has a 2xx: a 2xx that didn't send it
 * shows the application doesn't need it; else the next try sends the first 2xx's values without the fields not yet
 * checked. A 2xx to it shows the application doesn't need them, and its 400 named one field for another, as a query
 * parameter's value under the name of the body's field it fills; a 4xx shows the document is at fault.
 */
public final class OptionalCheck {

    private Map<String, String> due;
    private Map<String, String> firstSuccess;
    private List<String> checking = Collections.emptyList();
    private List<String> sentWithout = Collections.emptyList();
    private final Set<String> notNeeded = new HashSet<>();
    private final Set<String> checked = new HashSet<>();

    /**
     * @param operation the route's operation in an API document; null if it has none
     * @param required the fields the route sends every time, a 400 having named them as missing or the document
     *     requiring them
     * @return those the document marks optional
     */
    public static List<String> named(final Operation operation, final Collection<String> required) {
        return operation == null || !operation.isDescribed() ? Collections.emptyList()
                : required.stream().filter(operation::isOptional).collect(Collectors.toList());
    }

    /** @return whether the next try is the check */
    public boolean isDue() {
        return due != null;
    }

    /** @return the values the next try sends in place of the route's own, if the check is due; taken once */
    public Optional<Map<String, String>> take() {
        final Optional<Map<String, String>> values = Optional.ofNullable(due);
        sentWithout = due == null ? sentWithout : checking;
        due = null;
        return values;
    }

    /**
     * Notes a try's status: the check's result if the try was the check; else, with a 2xx, the fields it didn't send
     * as not needed; and then, with a 2xx so far, the check made due for the fields not yet checked.
     *
     * @param sent the values the try sent
     * @param named the fields the route needs that the document marks optional (see {@link #named})
     */
    public void after(final int status, final Map<String, String> sent, final List<String> named) {
        final boolean success = status / 100 == 2;
        if (!sentWithout.isEmpty()) {
            noteResult(success);
        } else if (success) {
            firstSuccess = firstSuccess == null ? new LinkedHashMap<>(sent) : firstSuccess;
            named.stream().filter(field -> !sent.containsKey(field)).forEach(notNeeded::add);
        }
        dueWithout(named);
    }

    // The check's result: the fields it left out aren't needed if it got a 2xx
    private void noteResult(final boolean success) {
        if (success) {
            notNeeded.addAll(sentWithout);
        }
        sentWithout = Collections.emptyList();
    }

    private void dueWithout(final List<String> named) {
        if (firstSuccess == null || due != null || !sentWithout.isEmpty()) {
            return;
        }
        final List<String> left = named.stream().filter(this::isUnchecked).collect(Collectors.toList());
        if (!left.isEmpty()) {
            checked.addAll(left);
            checking = left;
            due = new LinkedHashMap<>(firstSuccess);
            left.forEach(due::remove);
        }
    }

    // A field the first 2xx sent that no check has left out yet
    private boolean isUnchecked(final String field) {
        return firstSuccess.containsKey(field) && !checked.contains(field) && !notNeeded.contains(field);
    }

    /**
     * @param field a field a 400 named as missing
     * @return whether the application still needs it: true unless the check got a 2xx without it
     */
    public boolean isNeeded(final String field) {
        return !notNeeded.contains(field);
    }
}
