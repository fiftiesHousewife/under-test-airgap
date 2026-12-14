package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.errors.Rejections;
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
 * One route's check of the fields it was found to need that its API document marks optional: those a 400 named as
 * missing, and those a binary chop found. Once the route has a 2xx, a field its first 2xx didn't send isn't needed;
 * the others are checked when one joins them, all together, as the generated test of the document's fault leaves
 * them out: the next try sends the first 2xx's values without them. A 2xx to it shows the application doesn't need
 * them; a 400 naming one of them shows the document is at fault. Any other response settles nothing, as a 400 naming
 * another field, since the data may have changed since the first 2xx. An application may need one field only with
 * another, as a last name with a first, so checking each alone would find a fault the test doesn't.
 */
public final class OptionalCheck {

    private static final int BAD_REQUEST = 400;

    private Map<String, String> due;
    private Map<String, String> firstSuccess;
    private List<String> checking = Collections.emptyList();
    private List<String> sentWithout = Collections.emptyList();
    private final Set<String> notNeeded = new HashSet<>();
    private final Set<String> checked = new HashSet<>();
    private final Set<String> unsettled = new HashSet<>();
    private final List<Rejection> rejections = new ArrayList<>();
    private final FailedTry lastFailed = new FailedTry();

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
    public void after(final Answer answer, final Map<String, String> sent, final List<String> named) {
        final boolean success = answer.getStatus() / 100 == 2;
        lastFailed.note(answer, sent);
        if (!sentWithout.isEmpty()) {
            noteResult(answer);
        } else if (success) {
            firstSuccess = firstSuccess == null ? new LinkedHashMap<>(sent) : firstSuccess;
            named.stream().filter(field -> !sent.containsKey(field)).forEach(notNeeded::add);
        }
        dueWithout(named);
    }

    // The check's result: the fields it left out aren't needed if it got a 2xx, and are if it got a 400 naming one
    // of them; any other response, as a 404 for a row deleted since, shows neither
    private void noteResult(final Answer answer) {
        if (answer.getStatus() / 100 == 2) {
            notNeeded.addAll(sentWithout);
        } else if (answer.getStatus() != BAD_REQUEST || !Rejections.namesAny(answer.getBody(), sentWithout)) {
            unsettled.addAll(sentWithout);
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
            checking = named.stream().filter(this::isNeeded).collect(Collectors.toList());
            due = new LinkedHashMap<>(firstSuccess);
            checking.forEach(due::remove);
        }
    }

    // A field the first 2xx sent that no check has left out yet
    private boolean isUnchecked(final String field) {
        return firstSuccess.containsKey(field) && !checked.contains(field) && !notNeeded.contains(field);
    }

    /**
     * @param field a field a 400 named as missing
     * @return whether the application still needs it: true unless a 2xx was got without it, by the first 2xx or by
     *     the check, or the check got neither a 2xx nor a 400 naming it or another field it left out
     */
    public boolean isNeeded(final String field) {
        return !notNeeded.contains(field) && !unsettled.contains(field)
                && (firstSuccess == null || firstSuccess.containsKey(field));
    }

    /**
     * Keeps a field the document lists that the application rejected, alone or beside another, if the error is about
     * them: it names one of them, or names no field. An error naming another field, such as a name already taken,
     * comes from the data the try met, and a try sent again later may get a 2xx; so does one whose request broke a
     * unique key.
     *
     * @param found the fields of the item rejected, and those of the item it was rejected beside, if any
     * @param sent the values the try that settled it sent, if no try has failed: else the last failed try's are kept
     * @param message the application's error, as the generated test's reason quotes it; the last failed try's too
     */
    public void rejected(final Map.Entry<List<String>, List<String>> found, final Map<String, String> sent,
            final String message) {
        final String error = lastFailed.messageOr(message);
        if (isAbout(found, error) && !lastFailed.isUniqueKeyBroken()) {
            rejections.add(Rejection.of(found, lastFailed.sentOr(sent), error));
        }
    }

    private static boolean isAbout(final Map.Entry<List<String>, List<String>> found, final String message) {
        final List<String> fields = new ArrayList<>(found.getKey());
        fields.addAll(found.getValue());
        return !found.getKey().isEmpty()
                && (Rejections.firstNamed(message).isEmpty() || Rejections.namesAny(message, fields));
    }

    public List<Rejection> getRejections() {
        return Collections.unmodifiableList(rejections);
    }
}
