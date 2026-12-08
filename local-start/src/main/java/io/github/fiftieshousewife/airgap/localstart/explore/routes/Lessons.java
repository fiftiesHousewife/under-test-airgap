package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.openapi.MissingRows;
import io.github.fiftieshousewife.airgap.localstart.openapi.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// What a 400 or 404 to an operation teaches (see Rejections and MissingRows), counting only what it didn't already
// know: a field it names as missing is sent every time from then on; one it names as not taken, only in its own turn;
// a value it names as not valid, such as true for an integer an API document's example gave wrongly, is never sent for
// that field again; nor is an id it says names no row, and the field naming it, unless in the path, goes only in its
// own turn. A response that teaches is a find, so the route is tried again soon, since many APIs name one fault a
// response. The values it offers a field (see OfferedValues) are that field's first candidates from then on. A 415 to
// an operation sent with no body has it sent an empty JSON object.
final class Lessons {

    private static final List<Integer> TEACHING = Arrays.asList(400, 404);
    private static final int UNSUPPORTED_TYPE = 415;
    private final Map<String, Set<String>> notTaking = new HashMap<>();
    private final Map<String, Set<String>> offered = new HashMap<>();
    private final Set<String> lessonsCounted = new HashSet<>();

    // How many things the response taught that it hadn't before: each lesson about a field counts once, so one a
    // field swings between, such as missing and then not taken, can't keep the route first
    int learned(final Route route, final Page page, final Map<String, String> sent) {
        if (route.getOperation() == null || !TEACHING.contains(page.getStatus())) {
            return page.getStatus() == UNSUPPORTED_TYPE ? sentAsJson(route) : 0;
        }
        final Set<String> notValid = Rejections.withValuesNotValid(page.getBody(), sent.keySet());
        final Set<String> missingRows = MissingRows.named(page.getBody(), sent);
        strike(notValid, sent);
        strike(missingRows, sent);
        missingRows.removeIf(route.getOperation()::isInPath);
        final Set<String> alone = Rejections.toSendAlone(page.getBody(), sent.keySet());
        alone.removeAll(notValid);
        alone.addAll(missingRows);
        alone.forEach(route::sendAlone);
        final Set<String> missing = Rejections.toSend(route.getOperation(), page.getBody(), sent.keySet());
        missing.forEach(route::require);
        return (int) (taught(route, "not valid ", notValid) + taught(route, "alone ", alone)
                + taught(route, "missing ", missing) + taught(route, "offered ", offer(page, sent)));
    }

    // A 415 to an operation the document gives no body: its route sends an empty JSON object from then on
    private static int sentAsJson(final Route route) {
        final Operation operation = route.getOperation();
        if (operation == null || operation.withAnEmptyJsonBody() == operation) {
            return 0;
        }
        route.serving(operation.withAnEmptyJsonBody());
        return 1;
    }

    // Keeps the values the response offers each field, and returns the fields offered a value not offered before
    private Set<String> offer(final Page page, final Map<String, String> sent) {
        final Set<String> newly = new LinkedHashSet<>();
        OfferedValues.of(page.getBody(), sent).forEach((name, values) -> {
            if (offered.computeIfAbsent(key(name), each -> new LinkedHashSet<>()).addAll(values)) {
                newly.add(name);
            }
        });
        return newly;
    }

    // The values responses offered the field, in the order offered
    Set<String> offeredTo(final String name) {
        return offered.getOrDefault(key(name), new LinkedHashSet<>());
    }

    private void strike(final Set<String> names, final Map<String, String> sent) {
        names.forEach(name -> notTaking.computeIfAbsent(key(name), each -> new LinkedHashSet<>()).add(sent.get(name)));
    }

    private long taught(final Route route, final String lesson, final Set<String> names) {
        return names.stream().filter(name -> lessonsCounted.add(route.key() + " " + lesson + name)).count();
    }

    // The values, but those the field was said not to take; all of them if it was said not to take any, since then
    // the fault lies elsewhere, such as in another field
    List<String> valid(final String name, final Collection<String> values) {
        final Set<String> not = notTaking.getOrDefault(key(name), new LinkedHashSet<>());
        final List<String> valid = values.stream().filter(value -> !not.contains(value)).collect(Collectors.toList());
        return valid.isEmpty() ? values.stream().collect(Collectors.toList()) : valid;
    }

    private static String key(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
