package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Which field a route's try changes: a round's first try has every field at its best, then each try changes one
// field alone, in the order the route lists them (see Candidates).
public final class Turns {

    private Turns() {
    }

    // The field the route's next try changes from its best value, with the value these give it; null for the try with
    // every field at its best. Asked before the try is counted
    public static Map.Entry<String, String> changedIn(final Route route, final Map<String, String> values) {
        final String changed = changed(route);
        return changed == null ? null : new AbstractMap.SimpleImmutableEntry<>(changed, values.get(changed));
    }

    // The field the route's next try changes from its best value; null for the try with every field at its best
    static String changed(final Route route) {
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        final int at = route.roundTries() % (names.size() + 1) - 1;
        return at < 0 ? null : names.get(at);
    }

    // Where a field's candidates start this try: -1, for its best; in its own turn, the one after its best, or, for an
    // optional field, which its own turn is the first to send, or a part of a path, which its marker probe maps to the
    // column it is looked up by, its best
    static int turn(final Route route, final String name, final String changed) {
        if (!name.equals(changed)) {
            return -1;
        }
        return route.isOptional(name) || FieldNames.isInPath(route, name) ? 0 : 1;
    }

    // Its best, or in its own turn each candidate from the first given, a round at a time; its best if there is none
    // from there. An own turn that starts at its best sends its unique value marker first, so it is a marker probe
    static String pick(final List<String> each, final int first, final int round) {
        final List<String> order = first == 0 ? markerFirst(each) : each;
        return first < 0 || first >= order.size() ? order.get(0) : order.get(first + round % (order.size() - first));
    }

    private static List<String> markerFirst(final List<String> each) {
        final List<String> order = new ArrayList<>(each);
        order.stream().filter(UniqueValueMarkers::isMarker).findFirst().ifPresent(marker -> {
            order.remove(marker);
            order.add(0, marker);
        });
        return order;
    }
}
