package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.binarychop.BinaryChops;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.offers.Offers;
import io.github.fiftieshousewife.airgap.localstart.explore.struck.Blame;
import io.github.fiftieshousewife.airgap.localstart.explore.struck.StruckValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.Mentions;
import io.github.fiftieshousewife.airgap.localstart.openapi.MissingRows;
import io.github.fiftieshousewife.airgap.localstart.openapi.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// The corrections a 400, 403 or 404 to an operation makes to what the explorer sends it, each counted once, for that
// operation only. A value the request's SQL shows a lookup found no row for, or a foreign key refused, isn't sent for
// that field again, whatever else the try changed (EndpointSqlMapping, MissingRows#trusted). A field named as missing
// is sent every time; one named as not taken, or one of several holding an id said to name no row, only in its own
// turn, kept out of the example rounds with the rest of its item (see Mentions), unless required. A value named as not
// valid isn't sent again; those offered come first; one longer than an error said a field takes is cut, and one the
// settings give is kept. A 415, or a 400 or 5xx to a try of one value, has a JSON object sent. A 400 making none of
// these to a route with no 2xx starts a binary chop, and a 2xx a coverage chop (BinaryChops). A field an error's
// wording names is blamed if the try changed it, or two tries did.
final class Corrections {

    private static final List<Integer> CORRECTING = Arrays.asList(400, 403, 404);
    private final StruckValues struck = new StruckValues();
    private final Offers offers = new Offers();
    private final Blame blame = new Blame();
    private final Set<String> apart = new HashSet<>();
    private final Set<String> made = new HashSet<>();
    private final BinaryChops chops = new BinaryChops();
    private final Map<String, String> settings;
    private final SqlFacts sql;

    Corrections(final Map<String, String> settings, final SqlFacts sql) {
        this.settings = settings;
        this.sql = sql;
    }

    // The corrections the response made, and one for each try of a BinaryChop, which a 400 making none starts
    int newIn(final Route route, final Page page, final Map<String, String> sent) {
        final int found = corrected(route, page, sent) + struck.read(page.answer(), sent, name -> key(route, name));
        final Map.Entry<Integer, String> response = new AbstractMap.SimpleImmutableEntry<>(page.getStatus(),
                page.getBody());
        final List<String> chopped = chops.after(route.key(), response, field -> apart.contains(key(route, field)));
        chopped.stream().flatMap(name -> Turns.fieldsIn(route, name)).forEach(route::require);
        chops.settledLately(route.key()).forEach(each -> route.getCheck().rejected(each, sent, page.errorText()));
        final List<List<String>> unsent = Turns.unsentItems(route, sent, field -> apart.contains(key(route, field)));
        chops.cover(route.key(), unsent, page.getStatus());
        if (found == 0 && route.getAnswered() == 0) {
            chops.start(route.key(), unsent, response);
        }
        return found + (chops.isOn(route.key()) || !chopped.isEmpty() ? 1 : 0);
    }

    // The field the route's next try changes from its best (see Turns#changed); none in a BinaryChop's tries
    String changed(final Route route) {
        return chops.isOn(route.key()) ? null : Turns.changed(route);
    }

    private int corrected(final Route route, final Page page, final Map<String, String> sent) {
        final int opened = Turns.sentAsJson(route, page.getStatus());
        final String body = page.errorText();
        if (route.getOperation() == null || !CORRECTING.contains(page.correctedAs())) {
            return opened;
        }
        final Set<String> notValid = strike(route, blamed(route, Rejections.withValuesNotValid(body, sent)), sent);
        final Set<String> alone = Rejections.toSendAlone(body, sent);
        alone.removeAll(notValid);
        alone.addAll(missingRows(route, page, sent));
        alone.removeIf(name -> route.getOperation().isInPath(name) || isRequired(route, name));
        keptApart(route, alone, Mentions.of(body, sent.keySet()));
        final Set<String> missing = Rejections.toSend(route.getOperation(), page.isRejection() ? body : "", sent);
        missing.stream().flatMap(name -> Turns.fieldsIn(route, name)).forEach(route::require);
        return opened + (int) (counted(route, "not valid ", notValid) + counted(route, "alone ", alone)
                + counted(route, "missing ", missing) + counted(route, "offered ",
                offers.offer(route.key(), OfferedValues.of(body, sent))));
    }

    // The fields naming a row that isn't there, their values struck: those the SQL shows, and those the wording names
    // that the try is to blame for; or, if neither, each holding the id the wording names
    private Set<String> missingRows(final Route route, final Page page, final Map<String, String> sent) {
        final String body = page.errorText();
        final Set<String> notFound = sql.noRowFor(each -> MissingRows.trusted(page.correctedAs(), body, each));
        final Set<String> named = blamed(route, MissingRows.named(body, sent));
        notFound.stream().filter(sent::containsKey).forEach(named::add);
        final Set<String> fields = strike(route, named, sent);
        fields.addAll(MissingRows.holding(body, sent, notFound));
        return fields;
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
        return blame.blamed(route.key(), named, Turns.changed(route));
    }

    // Whether the try sends the field: one a BinaryChop adds, or one Turns#sends names but not one kept out of the
    // example rounds, nor one in the same item of an array or object as a field kept out, as a charge's due date
    boolean sends(final Route route, final String name, final String changed) {
        return chops.adds(route.key(), name) || Turns.sends(route, name, changed)
                && Turns.itemOf(route, name).noneMatch(field -> !field.equals(changed) && route.isOptional(field)
                && apart.contains(key(route, field)));
    }

    Set<String> offeredTo(final Route route, final String name) {
        return offers.to(route.key(), name);
    }

    // Strikes off the value sent in each field, and returns them
    private Set<String> strike(final Route route, final Set<String> names, final Map<String, String> sent) {
        names.stream().filter(name -> !FieldNames.setFor(settings, name).filter(sent.get(name)::equals).isPresent())
                .forEach(name -> struck.strike(key(route, name), sent.get(name)));
        return names;
    }

    private long counted(final Route route, final String correction, final Set<String> names) {
        return names.stream().filter(name -> made.add(route.key() + " " + correction + name)).count();
    }

    // The values, but those struck off (see StruckValues#valid), each cut to the most characters it may hold
    List<String> valid(final Route route, final String name, final Collection<String> values) {
        return struck.valid(key(route, name), sql.fitting(route.key(), name, values));
    }

    // An id a create made, which names a row from now
    void rowMade(final String id) {
        struck.rowMade(id);
    }

    private static String key(final Route route, final String name) {
        return route.key() + " " + name.toLowerCase(Locale.ROOT);
    }
}
