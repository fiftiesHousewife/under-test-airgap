package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.openapi.MissingRows;
import io.github.fiftieshousewife.airgap.localstart.openapi.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The corrections a 400 or 404 to an operation makes to what the explorer sends it (see Rejections and MissingRows),
// counting only those none made before: a field it names as missing is sent every time from then on; one it names as
// not taken, only in its own turn; a value it names as not valid, such as true for an integer an API document's example
// gave wrongly, is never sent for that field again; nor is an id it says names no row, and the field naming it, unless
// in the path, goes only in its own turn. A response that corrects is a find, so the route is tried again soon, since
// many APIs name one fault a response. The values it offers a field (see OfferedValues) are that field's first
// candidates from then on. A 415 to an operation sent with no body has it sent an empty JSON object. Each correction
// holds only for the operation whose response made it, since two operations' fields of one name may take different
// values; a try that changed one field from its best blames only that field, since a field the response names may be
// invalid only beside the changed one, as a date is under another date format; and a value the explore settings give a
// field is never struck off.
final class Corrections {

    private static final List<Integer> CORRECTING = Arrays.asList(400, 404);
    private static final int UNSUPPORTED_TYPE = 415;
    private final Map<String, Set<String>> notTaking = new HashMap<>();
    private final Map<String, Set<String>> offered = new HashMap<>();
    private final Set<String> made = new HashSet<>();
    private final Map<String, String> settings;

    // settings: the values the explore settings give, by field
    Corrections(final Map<String, String> settings) {
        this.settings = settings;
    }

    // How many corrections the response made that none made before: each about a field counts once, so one a field
    // swings between, such as missing and then not taken, can't keep the route first
    int newIn(final Route route, final Page page, final Map<String, String> sent) {
        if (route.getOperation() == null || !CORRECTING.contains(page.getStatus())) {
            return page.getStatus() == UNSUPPORTED_TYPE ? sentAsJson(route) : 0;
        }
        final Set<String> notValid = blamed(route, Rejections.withValuesNotValid(page.getBody(), sent.keySet()));
        final Set<String> missingRows = blamed(route, MissingRows.named(page.getBody(), sent));
        strike(route, notValid, sent);
        strike(route, missingRows, sent);
        missingRows.removeIf(route.getOperation()::isInPath);
        final Set<String> alone = Rejections.toSendAlone(page.getBody(), sent.keySet());
        alone.removeAll(notValid);
        alone.addAll(missingRows);
        alone.forEach(route::sendAlone);
        final Set<String> missing = Rejections.toSend(route.getOperation(), page.getBody(), sent.keySet());
        missing.forEach(route::require);
        return (int) (counted(route, "not valid ", notValid) + counted(route, "alone ", alone)
                + counted(route, "missing ", missing) + counted(route, "offered ", offer(route, page, sent)));
    }

    // The fields named that the try is to blame for: the one it changed from its best, if it changed one
    private static Set<String> blamed(final Route route, final Set<String> named) {
        final String changed = Turns.changed(route);
        if (changed != null) {
            named.retainAll(Collections.singleton(changed));
        }
        return named;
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
    private Set<String> offer(final Route route, final Page page, final Map<String, String> sent) {
        final Set<String> newly = new LinkedHashSet<>();
        OfferedValues.of(page.getBody(), sent).forEach((name, values) -> {
            if (offered.computeIfAbsent(key(route, name), each -> new LinkedHashSet<>()).addAll(values)) {
                newly.add(name);
            }
        });
        return newly;
    }

    // The values responses offered the field, in the order offered
    Set<String> offeredTo(final Route route, final String name) {
        return offered.getOrDefault(key(route, name), new LinkedHashSet<>());
    }

    private void strike(final Route route, final Set<String> names, final Map<String, String> sent) {
        names.stream().filter(name -> !FieldNames.setFor(settings, name).filter(sent.get(name)::equals).isPresent())
                .forEach(name -> notTaking.computeIfAbsent(key(route, name), each -> new LinkedHashSet<>())
                        .add(sent.get(name)));
    }

    private long counted(final Route route, final String correction, final Set<String> names) {
        return names.stream().filter(name -> made.add(route.key() + " " + correction + name)).count();
    }

    // The values, but those the field was said not to take; all of them if it was said not to take any, since then
    // the fault lies elsewhere, such as in another field
    List<String> valid(final Route route, final String name, final Collection<String> values) {
        final Set<String> not = notTaking.getOrDefault(key(route, name), new LinkedHashSet<>());
        final List<String> valid = values.stream().filter(value -> !not.contains(value)).collect(Collectors.toList());
        return valid.isEmpty() ? values.stream().collect(Collectors.toList()) : valid;
    }

    private static String key(final Route route, final String name) {
        return route.key() + " " + name.toLowerCase(Locale.ROOT);
    }
}
