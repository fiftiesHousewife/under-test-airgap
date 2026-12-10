package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.ArrayList;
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
 * One route's check of the fields a 400 named as missing that its API document marks optional. At the route's first
 * 2xx, the check is due: the next try sends that success's values without those fields. A 2xx to it shows the
 * application doesn't need them, and its 400 named one field for another, as a query parameter's value under the name
 * of the body's field it fills; a 4xx shows the document is at fault.
 */
public final class OptionalCheck {

    private Map<String, String> due;
    private List<String> checking = Collections.emptyList();
    private List<String> sentWithout = Collections.emptyList();
    private final Set<String> notNeeded = new HashSet<>();
    private boolean started;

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
     * Notes a try's status: the check's result if the try was the check, or else, at the route's first 2xx, the check
     * made due.
     *
     * @param sent the values the try sent
     * @param named the fields a 400 named as missing that the document marks optional (see {@link #named})
     */
    public void after(final int status, final Map<String, String> sent, final List<String> named) {
        final boolean success = status / 100 == 2;
        if (!sentWithout.isEmpty()) {
            if (success) {
                notNeeded.addAll(sentWithout);
            }
            sentWithout = Collections.emptyList();
        } else if (success && !started) {
            started = true;
            dueWithout(sent, named);
        }
    }

    private void dueWithout(final Map<String, String> sent, final List<String> named) {
        final List<String> left = new ArrayList<>(named);
        left.retainAll(sent.keySet());
        if (!left.isEmpty()) {
            checking = left;
            due = new LinkedHashMap<>(sent);
            left.forEach(due::remove);
        }
    }

    /**
     * @param field a field a 400 named as missing
     * @return whether the application still needs it: true unless the check got a 2xx without it
     */
    public boolean isNeeded(final String field) {
        return !notNeeded.contains(field);
    }
}
