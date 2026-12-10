package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.openapi.Mentions;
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

// The corrections a 400, 403 or 404 to an operation makes to what the explorer sends it, each counted once. A value
// whose lookup the request's SQL shows found no row isn't sent for that field again, as the wording says (see
// EndpointSqlMapping, MissingRows#trusted). A field the response names as missing is sent every time; one it names as
// not taken, or one of several holding an id it says names no row, only in its own turn, and out of the rounds that
// send every example with any field it mentions (see Mentions), unless the document or a 400 requires it. A value it
// names as not valid isn't sent for that field again; those it offers are the field's first candidates (see Rejections,
// OfferedValues). A 415 to an operation sent with no body, or a 400 or 5xx to one sent a single value, has it sent a
// JSON object. A correction holds only for the operation whose response made it. A try that changed one field from its
// best blames that field, as a date is invalid only under another date format; another field named is blamed once tries
// changing two different fields have named it. A value the explore settings give isn't struck off.
final class Corrections {

    private static final List<Integer> CORRECTING = Arrays.asList(400, 403, 404);
    private final Map<String, Set<String>> notTaking = new HashMap<>();
    private final Map<String, Set<String>> offered = new HashMap<>();
    private final Map<String, Set<String>> namedWhen = new HashMap<>();
    private final Set<String> apart = new HashSet<>();
    private final Set<String> made = new HashSet<>();
    private final Map<String, String> settings;
    private final SqlFacts sql;

    // settings: the values the explore settings give, by field; sql: what the requests' SQL shows
    Corrections(final Map<String, String> settings, final SqlFacts sql) {
        this.settings = settings;
        this.sql = sql;
    }

    int newIn(final Route route, final Page page, final Map<String, String> sent) {
        final int opened = sentAsJson(route, page.getStatus());
        if (route.getOperation() == null || !CORRECTING.contains(page.getStatus())) {
            return opened;
        }
        final Set<String> notValid = strike(route, Rejections.withValuesNotValid(page.getBody(), sent), sent);
        final Set<String> alone = Rejections.toSendAlone(page.getBody(), sent);
        alone.removeAll(notValid);
        final Set<String> notFound = MissingRows.trusted(page.getStatus(), page.getBody(), sql.lastNotFound());
        alone.addAll(strike(route, MissingRows.named(page.getBody(), sent, notFound), sent));
        alone.addAll(MissingRows.holding(page.getBody(), sent, notFound));
        alone.removeIf(name -> route.getOperation().isInPath(name) || isRequired(route, name));
        alone.forEach(route::sendAlone);
        alone.forEach(name -> apart.add(key(route, name)));
        Mentions.of(page.getBody(), sent.keySet()).forEach(name -> apart.add(key(route, name)));
        final Set<String> missing = missingIn(route, page, sent);
        missing.forEach(route::require);
        return opened + (int) (counted(route, "not valid ", notValid) + counted(route, "alone ", alone)
                + counted(route, "missing ", missing) + counted(route, "offered ", offer(route, page, sent)));
    }

    // Whether the document requires the field, or a 400 said it was missing
    private boolean isRequired(final Route route, final String name) {
        return !route.getOperation().isOptional(name) || made.contains(route.key() + " missing " + name);
    }

    // The fields a 400 names as missing; a 404 names a row that isn't there, under whatever name
    private static Set<String> missingIn(final Route route, final Page page, final Map<String, String> sent) {
        return page.getStatus() == 400 ? Rejections.toSend(route.getOperation(), page.getBody(), sent)
                : new HashSet<>();
    }

    private Set<String> blamed(final Route route, final Set<String> named) {
        final String changed = Turns.changed(route);
        if (changed != null) {
            named.removeIf(name -> !name.equals(changed) && namedBeside(route, name, changed) < 2);
        }
        return named;
    }

    // How many different changed fields the field has been named beside, this one counted
    private int namedBeside(final Route route, final String name, final String changed) {
        final Set<String> beside = namedWhen.computeIfAbsent(key(route, name), each -> new HashSet<>());
        beside.add(changed);
        return beside.size();
    }

    // Whether the try sends the field (see Turns#sends), but not one kept out of the rounds that send every example
    boolean sends(final Route route, final String name, final String changed) {
        return Turns.sends(route, name, changed)
                && (name.equals(changed) || !route.isOptional(name) || !apart.contains(key(route, name)));
    }

    // A response showing the application reads a JSON object it wasn't sent (Operation#opensAfter) has one sent
    private static int sentAsJson(final Route route, final int status) {
        final Operation operation = route.getOperation();
        if (operation == null || !operation.opensAfter(status)) {
            return 0;
        }
        route.setOperation(operation.withAnOpenJsonBody());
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

    // Strikes off the value sent in each named field the try is to blame for (see blamed), and returns those fields
    private Set<String> strike(final Route route, final Set<String> named, final Map<String, String> sent) {
        final Set<String> names = blamed(route, named);
        names.stream().filter(name -> !FieldNames.setFor(settings, name).filter(sent.get(name)::equals).isPresent())
                .forEach(name -> notTaking.computeIfAbsent(key(route, name), each -> new LinkedHashSet<>())
                        .add(sent.get(name)));
        return names;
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
