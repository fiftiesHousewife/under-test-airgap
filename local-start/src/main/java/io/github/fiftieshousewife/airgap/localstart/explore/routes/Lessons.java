package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.openapi.MissingRows;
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
// that field again; nor is an id it says names no row, and the field naming it goes only in its own turn. A response
// that teaches is a find, so the route is tried again soon, since many APIs name one fault a response.
final class Lessons {

    private static final List<Integer> TEACHING = Arrays.asList(400, 404);
    private final Map<String, Set<String>> notTaking = new HashMap<>();
    private final Set<String> lessonsCounted = new HashSet<>();

    // How many things the response taught that it hadn't before: each lesson about a field counts once, so one a
    // field swings between, such as missing and then not taken, can't keep the route first
    int learned(final Route route, final Page page, final Map<String, String> sent) {
        if (route.getOperation() == null || !TEACHING.contains(page.getStatus())) {
            return 0;
        }
        final Set<String> notValid = Rejections.withValuesNotValid(page.getBody(), sent.keySet());
        final Set<String> missingRows = MissingRows.named(page.getBody(), sent);
        missingRows.removeIf(route.getOperation()::isInPath);
        strike(notValid, sent);
        strike(missingRows, sent);
        final Set<String> alone = Rejections.toSendAlone(page.getBody(), sent.keySet());
        alone.removeAll(notValid);
        alone.addAll(missingRows);
        alone.forEach(route::sendAlone);
        final Set<String> missing = Rejections.toSend(route.getOperation(), page.getBody(), sent.keySet());
        missing.forEach(route::require);
        return (int) (taught(route, "not valid ", notValid) + taught(route, "alone ", alone)
                + taught(route, "missing ", missing));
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
