package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.openapi.errors.FieldPaths;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The fields a body sent that the code doesn't accept, from comparisons that looked a body's field names up among a set
 * of names, as code that checks each key of a request against the parameters it supports does. The names looked up
 * against one set are one object's keys: where they are two or more, and each is a name sent at one level of the
 * body, the set is the names the code accepts there, and each name sent there that it lacks is one the code doesn't
 * accept. A set looked up by one name is a value's closed set, and a set of as many items as the agent shows may have
 * been cut short, so neither shows any.
 */
public final class AcceptedNames {

    private static final int MOST_SHOWN = 50;

    private AcceptedNames() {
    }

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     * @return the paths of the fields the code doesn't accept
     */
    public static Set<String> refused(final List<Comparison> comparisons, final Map<String, String> body) {
        final Map<String, Set<String>> byLevel = body.keySet().stream()
                .collect(Collectors.groupingBy(AcceptedNames::levelOf, LinkedHashMap::new,
                        Collectors.toCollection(LinkedHashSet::new)));
        final Set<String> refused = new LinkedHashSet<>();
        lookedUp(comparisons).forEach((among, names) -> byLevel.values().stream()
                .filter(paths -> areKeysOf(names, paths))
                .forEach(paths -> paths.stream()
                        .filter(path -> !among.contains(nameOf(path)))
                        .forEach(refused::add)));
        return refused;
    }

    // The names looked up against each set shown whole
    private static Map<List<String>, Set<String>> lookedUp(final List<Comparison> comparisons) {
        final Map<List<String>, Set<String>> names = new LinkedHashMap<>();
        comparisons.stream()
                .filter(AcceptedNames::showsAWholeSet)
                .forEach(each -> each.getValues().stream()
                        .filter(Objects::nonNull)
                        .forEach(names.computeIfAbsent(each.getAmong(), ignored -> new LinkedHashSet<>())::add));
        return names;
    }

    private static boolean areKeysOf(final Set<String> lookedUp, final Set<String> paths) {
        final Set<String> names = paths.stream().map(AcceptedNames::nameOf).collect(Collectors.toSet());
        return lookedUp.size() > 1 && names.containsAll(lookedUp);
    }

    private static boolean showsAWholeSet(final Comparison comparison) {
        return comparison.getAmong() != null && !comparison.getAmong().isEmpty()
                && comparison.getAmong().size() < MOST_SHOWN;
    }

    static String nameOf(final String path) {
        final String whole = withoutItems(path);
        return whole.substring(whole.lastIndexOf('.') + 1);
    }

    private static String levelOf(final String path) {
        final String whole = withoutItems(path);
        return whole.lastIndexOf('.') < 0 ? "" : whole.substring(0, whole.lastIndexOf('.'));
    }

    // The path to the list itself, each item's index taken off its end (see FieldPaths)
    private static String withoutItems(final String path) {
        String whole = path;
        while (FieldPaths.indexOf(whole).isPresent()) {
            whole = FieldPaths.nameOf(whole);
        }
        return whole;
    }
}
