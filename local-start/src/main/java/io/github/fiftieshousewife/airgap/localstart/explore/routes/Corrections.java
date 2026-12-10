package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.binarychop.BinaryChops;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.offers.Offers;
import io.github.fiftieshousewife.airgap.localstart.openapi.Mentions;
import io.github.fiftieshousewife.airgap.localstart.openapi.MissingRows;
import io.github.fiftieshousewife.airgap.localstart.openapi.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import java.util.AbstractMap;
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

// The corrections a 400, 403 or 404 to an operation makes to what the explorer sends it, each counted once, for that
// operation only. A value whose lookup the request's SQL shows found no row isn't sent for that field again
// (EndpointSqlMapping, MissingRows#trusted). A field named as missing is sent every time; one named as not taken, or
// one of several holding an id said to name no row, only in its own turn, kept out of the example rounds with the rest
// of its item (see Mentions), unless required. A value named as not valid isn't sent again; those offered come first.
// A 415 to an operation sent no body, or a 400 or 5xx to one sent one value, has it sent a JSON object. A 400 making
// none of these to a route with no 2xx starts a BinaryChop. A try changing one field blames it; another field named is
// blamed once tries changing two different fields have named it. A value the explore settings give isn't struck off.
final class Corrections {

    private static final List<Integer> CORRECTING = Arrays.asList(400, 403, 404);
    private final Map<String, Set<String>> notTaking = new HashMap<>();
    private final Offers offers = new Offers();
    private final Map<String, Set<String>> namedWhen = new HashMap<>();
    private final Set<String> apart = new HashSet<>();
    private final Set<String> made = new HashSet<>();
    private final BinaryChops chops = new BinaryChops();
    private final Map<String, String> settings;
    private final SqlFacts sql;

    // settings: the values the explore settings give, by field; sql: what the requests' SQL shows
    Corrections(final Map<String, String> settings, final SqlFacts sql) {
        this.settings = settings;
        this.sql = sql;
    }

    // The corrections the response made, and one for each try of a BinaryChop, which a 400 making none starts
    int newIn(final Route route, final Page page, final Map<String, String> sent) {
        final int found = corrected(route, page, sent);
        final Map.Entry<Integer, String> response = new AbstractMap.SimpleImmutableEntry<>(page.getStatus(),
                page.getBody());
        final List<String> chopped = chops.after(route.key(), response, field -> apart.contains(key(route, field)));
        chopped.forEach(route::require);
        if (found == 0 && route.getAnswered() == 0) {
            chops.start(route.key(), Turns.unsentItems(route, sent, field -> apart.contains(key(route, field))),
                    response);
        }
        return found + (chops.isOn(route.key()) || !chopped.isEmpty() ? 1 : 0);
    }

    // The field the route's next try changes from its best (see Turns#changed); none in a BinaryChop's tries
    String changed(final Route route) {
        return chops.isOn(route.key()) ? null : Turns.changed(route);
    }

    private int corrected(final Route route, final Page page, final Map<String, String> sent) {
        final int opened = Turns.sentAsJson(route, page.getStatus());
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
        keptApart(route, alone, Mentions.of(page.getBody(), sent.keySet()));
        final Set<String> missing = page.getStatus() == 400
                ? Rejections.toSend(route.getOperation(), page.getBody(), sent) : new HashSet<>();
        missing.forEach(route::require);
        return opened + (int) (counted(route, "not valid ", notValid) + counted(route, "alone ", alone)
                + counted(route, "missing ", missing) + counted(route, "offered ",
                offers.offer(route.key(), OfferedValues.of(page.getBody(), sent))));
    }

    private void keptApart(final Route route, final Set<String> alone, final Set<String> mentioned) {
        alone.forEach(route::sendAlone);
        alone.forEach(name -> apart.add(key(route, name)));
        mentioned.forEach(name -> apart.add(key(route, name)));
    }

    // Whether the document requires the field, or a 400 said it was missing
    private boolean isRequired(final Route route, final String name) {
        return !route.getOperation().isOptional(name) || made.contains(route.key() + " missing " + name);
    }

    private Set<String> blamed(final Route route, final Set<String> named) {
        final String changed = Turns.changed(route);
        if (changed != null) {
            named.removeIf(name -> !name.equals(changed) && namedBeside(route, name, changed) < 2);
        }
        return named;
    }

    private int namedBeside(final Route route, final String name, final String changed) {
        final Set<String> beside = namedWhen.computeIfAbsent(key(route, name), each -> new HashSet<>());
        beside.add(changed);
        return beside.size();
    }

    // Whether the try sends the field: one a BinaryChop adds, or one Turns#sends names but not one kept out of the
    // example rounds, nor one in the same item of an array or object as a field kept out, as a charge's due date
    boolean sends(final Route route, final String name, final String changed) {
        return chops.adds(route.key(), name) || Turns.sends(route, name, changed)
                && Turns.itemOf(route, name).noneMatch(field -> !field.equals(changed) && route.isOptional(field)
                && apart.contains(key(route, field)));
    }

    // The values responses offered the field, in the order offered
    Set<String> offeredTo(final Route route, final String name) {
        return offers.to(route.key(), name);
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
