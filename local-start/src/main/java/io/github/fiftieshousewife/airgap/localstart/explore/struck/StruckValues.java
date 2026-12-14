package io.github.fiftieshousewife.airgap.localstart.explore.struck;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.Answer;
import io.github.fiftieshousewife.airgap.localstart.openapi.errors.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.errors.Rejections;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * The values each field was found not to take, each kept under its route and field: struck off, so the field isn't
 * sent them again, until a create makes a row with that id. An id a response said names no row may name one once a
 * create has made it, as an id sent before any row of its table exists does.
 */
public final class StruckValues {

    private final Map<String, Set<String>> notTaking = new HashMap<>();
    private final Map<String, Integer> mostCharacters = new HashMap<>();
    private final WrittenDates dates = new WrittenDates();

    /**
     * @param field the route and the field, as one key
     * @param value the value it was sent
     */
    public void strike(final String field, final String value) {
        notTaking.computeIfAbsent(field, ignoredEach -> new LinkedHashSet<>()).add(value);
        dates.struck(field, value);
    }

    /**
     * Reads what a response shows of how each field sent is written: the most characters a 400 said it takes, the
     * fewest if it said more than one (see Rejections#mostCharacters); a date pattern an error quoted for it (see
     * OfferedValues#datePatterns); and, for a 2xx, the format of a date sent.
     *
     * @param answer the response
     * @param sent the fields the request held, with their values
     * @param keyOf the key of the route and a field
     * @return how many fields' limits or patterns are new
     */
    public int read(final Answer answer, final Map<String, String> sent, final UnaryOperator<String> keyOf) {
        if (answer.getStatus() / 100 == 2) {
            dates.accepted(sent.values());
        }
        return dates.quoted(OfferedValues.datePatterns(answer.getBody(), sent), keyOf)
                + limited(Rejections.mostCharacters(answer.getBody(), sent), keyOf);
    }

    int limited(final Map<String, Integer> limits, final UnaryOperator<String> keyOf) {
        int fewer = 0;
        for (final Map.Entry<String, Integer> limit : limits.entrySet()) {
            final String field = keyOf.apply(limit.getKey());
            if (limit.getValue() < mostCharacters.getOrDefault(field, Integer.MAX_VALUE)) {
                mostCharacters.put(field, limit.getValue());
                fewer++;
            }
        }
        return fewer;
    }

    /**
     * @param field the route and the field, as one key
     * @param values the values it may be sent, in order
     * @return those not struck off, each date written as the field takes them (see WrittenDates) and each cut to the
     *     most characters a 400 said the field takes; all of them if every one is struck off, since then the fault
     *     lies elsewhere, such as in another field
     */
    public List<String> valid(final String field, final Collection<String> values) {
        final Set<String> not = notTaking.getOrDefault(field, new LinkedHashSet<>());
        final int most = mostCharacters.getOrDefault(field, Integer.MAX_VALUE);
        final List<String> valid = values.stream().filter(value -> !not.contains(value)).collect(Collectors.toList());
        return (valid.isEmpty() ? new ArrayList<>(values) : valid).stream()
                .map(value -> UniqueValueMarkers.cut(dates.written(field, value), most)).distinct()
                .collect(Collectors.toList());
    }

    /** @param id an id a create made, struck off no field from now, as it names a row */
    public void rowMade(final String id) {
        notTaking.values().forEach(values -> values.remove(id));
    }
}
