package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the application's code compared each of a try's fields with, by the field's whole path, so two nested fields
 * with the same last part stay apart. A comparison is a field's when one of its values is the one value only that
 * field was sent, or else when the getter or field it read is named as the last part of exactly one field's path. A
 * comparison that shows a whole closed set (see {@code Taken}: an enum's constants, an array's places, a boolean's
 * values) gives that set, as {@code enum}; any other gives the values it compared the field with, the one sent left
 * out, as {@code examples}: values to try, from a constant it was found equal to or not, a collection looked in or a
 * prefix looked for; the value sent among them where the code found it among several it compared it with (see {@code
 * FoundAmong}). Two whole numbers ordered give none: that is a bound, as a check that an id is above zero is. A
 * comparison at a place an earlier try got past the same way (see {@link PassedPlaces}) gives none; one at a place
 * an earlier try got past otherwise gives the value that try sent there, and none of its own. Of a field's dates and
 * numbers ordered with others, a value offered keeps the side of each ordering passed (see {@code PassedOrderings}). A
 * regular expression the field was matched with is its {@code pattern}, never a value to try.
 */
public final class ComparedPaths {

    private static final String MATCHES = "matches";

    private ComparedPaths() {
    }

    /**
     * @param path a field's path, such as {@code rules[0].order}
     * @return the last part of its name, {@code order}
     */
    public static String lastPart(final String path) {
        return ComparedField.lastPart(path);
    }

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     * @return for each field's path the comparisons were of, its values by keyword, {@code enum} or {@code examples}
     */
    public static Map<String, Map<String, List<String>>> byKeyword(final List<Comparison> comparisons,
            final Map<String, String> body) {
        return byKeyword(TriedComparisons.of(comparisons), body);
    }

    /**
     * @param tried the comparisons a try's request met, and the places it passed
     * @param body the try's body, by each field's path
     * @return for each field's path the comparisons were of, its values by keyword; none from a comparison passed
     */
    public static Map<String, Map<String, List<String>>> byKeyword(final TriedComparisons tried,
            final Map<String, String> body) {
        final Map<String, List<Comparison>> byField = new LinkedHashMap<>();
        tried.getComparisons().forEach(each -> FieldOfComparison.pathOf(each, tried, body)
                .ifPresent(field -> byField.computeIfAbsent(field, ignored -> new ArrayList<>()).add(each)));
        final Map<String, Map<String, List<String>>> values = new LinkedHashMap<>();
        byField.forEach((field, compared) -> {
            final Map<String, List<String>> kept = kept(keywordsOf(compared, tried, body.get(field)));
            if (!kept.isEmpty()) {
                values.put(field, kept);
            }
        });
        return values;
    }

    // The values an earlier try got past a place with, where it came out otherwise there; then the field's orderings
    // read together (see PassedOrderings), and its other comparisons no try got past one at a time
    private static Map<String, Set<String>> keywordsOf(final List<Comparison> compared, final TriedComparisons tried,
            final String sent) {
        final Map<String, Set<String>> byKeyword = new LinkedHashMap<>();
        compared.stream()
                .map(tried::gotPastWith)
                .filter(values -> !values.isEmpty())
                .forEach(examples(byKeyword)::addAll);
        compared.stream()
                .filter(each -> !OrderedSides.compares(each) && tried.isOpen(each))
                .forEach(each -> add(byKeyword, each, sent));
        final List<Comparison> orderings = compared.stream()
                .filter(each -> OrderedSides.compares(each) && tried.gotPastWith(each).isEmpty())
                .collect(Collectors.toList());
        if (!orderings.isEmpty()) {
            examples(byKeyword).addAll(PassedOrderings.offered(orderings, tried, sent));
        }
        if (FoundAmong.of(compared, sent)) {
            examples(byKeyword).add(sent);
        }
        return byKeyword;
    }

    private static Set<String> examples(final Map<String, Set<String>> byKeyword) {
        return byKeyword.computeIfAbsent("examples", ignored -> new LinkedHashSet<>());
    }

    private static Map<String, List<String>> kept(final Map<String, Set<String>> byKeyword) {
        final Map<String, List<String>> kept = new LinkedHashMap<>();
        byKeyword.forEach((keyword, taken) -> {
            if (!taken.isEmpty()) {
                kept.put(keyword, Collections.unmodifiableList(new ArrayList<>(taken)));
            }
        });
        return kept;
    }

    private static void add(final Map<String, Set<String>> byKeyword, final Comparison comparison,
            final String sent) {
        if (MATCHES.equals(comparison.getKind())) {
            comparison.getValues().stream()
                    .filter(value -> value != null && !value.equals(sent))
                    .forEach(byKeyword.computeIfAbsent("pattern", ignored -> new LinkedHashSet<>())::add);
            return;
        }
        final boolean closed = Taken.closes(comparison);
        byKeyword.computeIfAbsent(closed ? "enum" : "examples", ignored -> new LinkedHashSet<>())
                .addAll(closed ? Taken.whole(comparison, sent) : Taken.of(comparison, sent));
    }
}
