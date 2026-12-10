package io.github.fiftieshousewife.airgap.localstart.explore.struck;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The values each field was found not to take, each kept under its route and field: struck off, so the field isn't
 * sent them again, until a create makes a row with that id. An id a response said names no row may name one once a
 * create has made it, as an id sent before any row of its table exists does.
 */
public final class StruckValues {

    private final Map<String, Set<String>> notTaking = new HashMap<>();

    /**
     * @param field the route and the field, as one key
     * @param value the value it was sent
     */
    public void strike(final String field, final String value) {
        notTaking.computeIfAbsent(field, each -> new LinkedHashSet<>()).add(value);
    }

    /**
     * @param field the route and the field, as one key
     * @param values the values it may be sent, in order
     * @return those not struck off; all of them if every one is, since then the fault lies elsewhere, such as in
     *     another field
     */
    public List<String> valid(final String field, final Collection<String> values) {
        final Set<String> not = notTaking.getOrDefault(field, new LinkedHashSet<>());
        final List<String> valid = values.stream().filter(value -> !not.contains(value)).collect(Collectors.toList());
        return valid.isEmpty() ? new ArrayList<>(values) : valid;
    }

    /** @param id an id a create made, struck off no field from now, as it names a row */
    public void rowMade(final String id) {
        notTaking.values().forEach(values -> values.remove(id));
    }
}
