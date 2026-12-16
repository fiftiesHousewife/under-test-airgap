package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.CheckedOffers;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.OfferedValues;
import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

// The values to send each text field whose value isn't among those the create's model holds for it (see
// CreateRules), and each number field when those values are numbers, as reference data kept in code is. A field of
// another type is left alone: an enum's constant is sent as its name, which only a text field takes. Then the values
// to send each field whose value the model's limits don't take, of any type (see CheckedOffers), over those. A field
// holding one of the code's values the failure names is sent those after it, as a value the code takes may still
// fail, as a delivery method with no provider set up does
final class TakenValues {

    private static final List<String> NUMBER_TYPES = Arrays.asList("integer", "number");
    private static final Pattern NUMBER = Pattern.compile("^-?\\d+(\\.\\d+)?$");
    private static final List<String> QUOTE_MARKS = Arrays.asList("'", "\"", "`");

    private TakenValues() {
    }

    static Map<String, Set<String>> offers(final Map<String, Field> fields, final Map<String, String> sent,
            final TryOutcome outcome) {
        final Map<String, List<String>> taken = outcome.getCodeValues();
        final Map<String, Set<String>> offers = new LinkedHashMap<>();
        final Set<String> named = namedSent(fields, sent, outcome);
        fields.forEach((name, field) -> Optional.ofNullable(taken.get(name))
                .filter(values -> fits(field, values) && !values.contains(sent.get(name)))
                .ifPresent(values -> offers.put(name, exampleFirst(field, values))));
        final Map<String, String> types = new LinkedHashMap<>();
        fields.forEach((name, field) -> types.put(name, field.getType()));
        offers.putAll(CheckedOffers.of(types, sent, outcome.getCodeChecks()));
        final Set<String> valued = new LinkedHashSet<>(offers.keySet());
        valued.addAll(OfferedValues.of(textOf(outcome), sent).keySet());
        if (canChange(named, fields, valued)) {
            offers.keySet().retainAll(named);
        }
        return offers;
    }

    // What offered each field its values: the code's checks, where they offer it any, else the create's rules (see
    // CreateRules), the values after the one sent where that is among them
    static Map<String, String> offeredBy(final Map<String, Field> fields, final Map<String, String> sent,
            final TryOutcome outcome) {
        final Map<String, String> types = new LinkedHashMap<>();
        fields.forEach((name, field) -> types.put(name, field.getType()));
        final Map<String, String> by = new LinkedHashMap<>();
        outcome.getCodeValues().forEach((field, values) -> by.put(field, values.contains(sent.get(field))
                ? "the values after the one sent" : "the create's rules"));
        CheckedOffers.of(types, sent, outcome.getCodeChecks()).keySet()
                .forEach(field -> by.put(field, "the code's checks"));
        return by;
    }

    // A closed set's values with the field's own example first where the set holds it, as a field left out and sent
    // again keeps the value it had: a locale back in a body is en, not the first of every language's code
    private static Set<String> exampleFirst(final Field field, final List<String> values) {
        final Set<String> ordered = new LinkedHashSet<>();
        if (field.getExample() != null && values.contains(field.getExample())) {
            ordered.add(field.getExample());
        }
        ordered.addAll(values);
        return ordered;
    }

    // The fields the try sent that the failure, with the exception thrown, names: while one of them can still
    // change, being optional or offered values by the code or the text, the code's values go only to them, as
    // the failure is about them. "Fixed Length is only allowed with the advanced strategy" names fixedLength, so
    // an optional fixedLength is left out first, and the strategy the code compares with the advanced one keeps
    // its value, as the rule may hold only while it is sent
    private static Set<String> namedSent(final Map<String, Field> fields, final Map<String, String> sent,
            final TryOutcome outcome) {
        final String text = textOf(outcome);
        final Set<String> named = FailureText.named(FailureText.codesAsWords(outcome.getThrown() == null ? text
                : text + "\n" + FailureText.asProse(outcome.getThrown())), fields.keySet());
        named.retainAll(sent.keySet());
        return named;
    }

    // Whether a field the failure names can still change: left out, being optional, or offered values by the code or
    // the text
    private static boolean canChange(final Set<String> named, final Map<String, Field> fields,
            final Set<String> valued) {
        return named.stream().anyMatch(name -> !fields.get(name).isRequired() || valued.contains(name));
    }

    private static String textOf(final TryOutcome outcome) {
        return outcome.getText() == null ? "" : outcome.getText();
    }

    // Each text field holding one of the values the code takes, the values after it, in the code's order; those holding
    // the last left out, so each is tried once. None when the failure quotes a value another field was sent, as
    // "Invalid type 'x7k2'" does, as it is about that field
    static Map<String, Set<String>> after(final Map<String, Field> fields, final Map<String, String> sent,
            final TryOutcome outcome) {
        final Map<String, Set<String>> after = new LinkedHashMap<>();
        fields.forEach((name, field) -> Optional.ofNullable(outcome.getCodeValues().get(name))
                .filter(values -> fits(field, values) && values.contains(sent.get(name)))
                .map(values -> values.subList(values.indexOf(sent.get(name)) + 1, values.size()))
                .filter(rest -> !rest.isEmpty()).ifPresent(rest -> after.put(name, new LinkedHashSet<>(rest))));
        final String text = textOf(outcome);
        if (sent.entrySet().stream().anyMatch(each -> !after.containsKey(each.getKey())
                && quotes(text, each.getValue()))) {
            after.clear();
        }
        return after;
    }

    private static boolean quotes(final String text, final String value) {
        return value != null && !value.isEmpty() && QUOTE_MARKS.stream()
                .anyMatch(mark -> text.contains(mark + value + mark));
    }

    // Whether the field takes the values: a text field any, and a number field numbers, as the ids an enum's
    // constants hold are
    private static boolean fits(final Field field, final List<String> values) {
        return isText(field) || NUMBER_TYPES.contains(field.getType())
                && values.stream().allMatch(NUMBER.asPredicate());
    }

    private static boolean isText(final Field field) {
        final String type = field.getType();
        return type == null || type.isEmpty() || "string".equals(type) || JavaTypes.isText(type);
    }
}
