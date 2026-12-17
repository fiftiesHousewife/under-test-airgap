package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What the application's code compared each of a try's fields with, by the field's whole path, so two nested fields
 * with the same last part stay apart. A comparison is a field's when one of its values is the one value only that
 * field was sent, or else when the getter or field it read is named as the last part of exactly one field's path. A
 * comparison that shows a whole closed set (see {@code Taken}: an enum's constants, an array's places, a boolean's
 * values) gives that set, as {@code enum}; any other gives the values it compared the field with, the one sent left
 * out, as {@code examples}: values to try, from a constant it was found equal to or not, a collection looked in or a
 * prefix looked for; the value sent among them where the code found it among several it compared it with (see {@code
 * FoundAmong}). Two whole numbers ordered give none: that is a bound, as a check that an id is above zero is. Of a
 * field's dates and numbers ordered with others, only the last is taken as failed (see {@code PassedOrderings}). A
 * regular expression the field was matched with is its {@code pattern}, never a value to try.
 */
public final class ComparedPaths {

    private static final String MATCHES = "matches";
    private static final List<String> BOOLEANS = Arrays.asList("true", "false");
    private static final Pattern SMALL_NUMBER = Pattern.compile("-?\\d{1,2}");

    private ComparedPaths() {
    }

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     * @return for each field's path the comparisons were of, its values by keyword, {@code enum} or {@code examples}
     */
    public static Map<String, Map<String, List<String>>> byKeyword(final List<Comparison> comparisons,
            final Map<String, String> body) {
        final Map<String, List<Comparison>> byField = new LinkedHashMap<>();
        comparisons.forEach(each -> pathOf(each, body)
                .ifPresent(field -> byField.computeIfAbsent(field, ignored -> new ArrayList<>()).add(each)));
        final Map<String, Map<String, List<String>>> values = new LinkedHashMap<>();
        byField.forEach((field, compared) -> {
            final Map<String, List<String>> kept = kept(keywordsOf(compared, body.get(field)));
            if (!kept.isEmpty()) {
                values.put(field, kept);
            }
        });
        return values;
    }

    // A field's orderings are read together (see PassedOrderings), and its other comparisons one at a time
    private static Map<String, Set<String>> keywordsOf(final List<Comparison> compared, final String sent) {
        final Map<String, Set<String>> byKeyword = new LinkedHashMap<>();
        compared.stream().filter(each -> !OrderedSides.compares(each)).forEach(each -> add(byKeyword, each, sent));
        final List<Comparison> orderings = compared.stream().filter(OrderedSides::compares)
                .collect(Collectors.toList());
        if (!orderings.isEmpty()) {
            examples(byKeyword).addAll(PassedOrderings.offered(orderings, sent));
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

    private static Optional<String> pathOf(final Comparison comparison, final Map<String, String> body) {
        return byValue(comparison, body).map(Optional::of).orElseGet(() -> byRead(comparison, body));
    }

    // The path of the one field sent one of the comparison's values. A comparison of a value read by a getter of a
    // property the body lacks is that property's, whatever value it holds; and true or false, or a whole number below
    // 100, which code compares everywhere, as a loop compares its counter, ties a comparison to no field
    static Optional<String> byValue(final Comparison comparison, final Map<String, String> body) {
        if (readsAnotherProperty(comparison, body)) {
            return Optional.empty();
        }
        for (final String value : comparison.getValues()) {
            final List<String> fields = matchable(value) ? body.entrySet().stream()
                    .filter(field -> value.equals(field.getValue()))
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList()) : Collections.emptyList();
            if (fields.size() == 1) {
                return Optional.of(fields.get(0));
            }
        }
        return Optional.empty();
    }

    private static boolean matchable(final String value) {
        return value != null && !value.isEmpty() && !BOOLEANS.contains(value) && !SMALL_NUMBER.matcher(value).matches();
    }

    private static boolean readsAnotherProperty(final Comparison comparison, final Map<String, String> body) {
        final String read = comparison.getRead();
        return read != null && ComparedField.isGetter(read) && body.keySet().stream()
                .noneMatch(path -> ComparedField.lastPart(path).equals(ComparedField.property(read)));
    }

    private static Optional<String> byRead(final Comparison comparison, final Map<String, String> body) {
        if (comparison.getRead() == null) {
            return Optional.empty();
        }
        final String name = ComparedField.property(comparison.getRead());
        final List<String> fields = body.keySet().stream().filter(path -> ComparedField.lastPart(path).equals(name))
                .collect(Collectors.toList());
        return fields.size() == 1 ? Optional.of(fields.get(0)) : Optional.empty();
    }
}
