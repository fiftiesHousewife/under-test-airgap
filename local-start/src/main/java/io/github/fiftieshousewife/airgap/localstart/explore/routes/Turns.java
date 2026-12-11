package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Which field a route's try changes: a round's first try has every field at its best, then each try changes one
// field alone, in the order the route lists them (see Candidates); and which fields a try sends.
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

    // Whether the try sends the field: the one it changes, each the route requires, and, from the second round in every
    // other one, each the document gives an example for. The first round sends the required fields alone, so each a
    // 400 names as missing joins them before any optional field can break a rule; an API can ask for fields it doesn't
    // name, as a client's name, which the examples hold, while examples sent together can break a rule between them
    static boolean sends(final Route route, final String name, final String changed) {
        final int round = route.roundTries() / (route.getFields().size() + 1);
        return name.equals(changed) || !route.isOptional(name) || round % 2 != 0 && hasExample(route, name);
    }

    // The field and the others in the same item of an array or object, those whose names share all but the last part
    static Stream<String> itemOf(final Route route, final String name) {
        final String item = name.substring(0, name.lastIndexOf('.') + 1);
        return item.isEmpty() ? Stream.of(name)
                : route.getFields().keySet().stream().filter(field -> field.equals(name) || isIn(field, item));
    }

    // The optional fields the try didn't send, each with the rest of its item of an array or object (see BinaryChops),
    // but those whose item holds a field kept out
    static List<List<String>> unsentItems(final Route route, final Map<String, String> sent,
            final Predicate<String> keptOut) {
        final Map<String, List<String>> items = new LinkedHashMap<>();
        route.getFields().keySet().stream().filter(name -> route.isOptional(name) && !sent.containsKey(name))
                .forEach(name -> items.computeIfAbsent(itemNamed(name), ignoredItem -> new ArrayList<>()).add(name));
        return items.values().stream().filter(item -> item.stream().noneMatch(keptOut))
                .collect(Collectors.toList());
    }

    // The fields a name a response gave stands for: those in it, if it names an object or array; else itself
    static Stream<String> fieldsIn(final Route route, final String name) {
        final List<String> inside = route.getFields().keySet().stream().filter(field -> field.startsWith(name + "."))
                .collect(Collectors.toList());
        return inside.isEmpty() ? Stream.of(name) : inside.stream();
    }

    // A response showing the application reads a JSON object it wasn't sent (Operation#opensAfter) has one sent
    static int sentAsJson(final Route route, final int status) {
        final Operation operation = route.getOperation();
        if (operation == null || !operation.opensAfter(status)) {
            return 0;
        }
        route.setOperation(operation.withAnOpenJsonBody());
        return 1;
    }

    private static String itemNamed(final String name) {
        final String item = name.substring(0, name.lastIndexOf('.') + 1);
        return item.isEmpty() ? name : item;
    }

    private static boolean isIn(final String field, final String item) {
        return field.startsWith(item) && field.indexOf('.', item.length()) < 0;
    }

    private static boolean hasExample(final Route route, final String name) {
        return route.getOperation() != null && !route.getOperation().fields().getOrDefault(name, "").isEmpty();
    }

    // Where a field's candidates start this try: -1, for its best; in its own turn, its best, so its first own turn is
    // a marker probe, which maps it to the column it is looked up by, a required field's as well
    static int turn(final Route route, final String name, final String changed) {
        return name.equals(changed) ? 0 : -1;
    }

    // Its best, or in its own turns each candidate from the first given, one a turn; its best if there is none from
    // there. Own turns that start at its best send its unique value marker first, so the first is a marker probe
    static String pick(final List<String> each, final int first, final int turns) {
        final List<String> order = first == 0 ? markerFirst(each) : each;
        return first < 0 || first >= order.size() ? order.get(0) : order.get(first + turns % (order.size() - first));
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
