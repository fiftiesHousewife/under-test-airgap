package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fit;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fitted;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.SentDates;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Each create's first try. Each field whose example is a date is sent the run's date, written as the example is, so a
 * row is never dated before a row made earlier in the run. Each other field with an example is sent it, true-or-false
 * fields too, as an example is the value most likely to be accepted. A text, number, email or UUID field with no
 * example, or whose example another field shares, is sent its marker, written as its format holds it, so the SQL
 * shows the column its value reaches or is looked up by. A field whose Java type a marker can't hold, such as a
 * currency, is sent its type's plain value (see JavaTypes). A list or an object with no example is left out until a
 * failure names it. A field held equal to another is sent the other's value.
 */
public final class FirstBodies {

    private static final String ISO_DATE = "yyyy-MM-dd";
    private static final List<String> MARKED_JSON_TYPES = Arrays.asList("string", "integer", "number");

    private final UniqueValueMarkers markers;
    private final LocalDate today;
    private final String salt;

    /**
     * @param markers the run's markers, so each field's marker is unique in the run
     * @param today the run's date
     * @param salt a value of the run's own, from which a field gets a marker no earlier run sent, when the database
     *     already holds the one it was sent
     */
    public FirstBodies(final UniqueValueMarkers markers, final LocalDate today, final String salt) {
        this.markers = markers;
        this.today = today;
        this.salt = salt;
    }

    /**
     * @param create the create, such as {@code POST /loans}, so its fields' markers are its own
     * @param fields the fields the API document lists for its body
     * @param model the create's rules, which each value sent meets where a value is known to (see BodyValues)
     * @return its first try
     */
    public FirstBody of(final String create, final Collection<Field> fields, final CreateRequestRules model) {
        final Set<String> shared = Field.sharedExamples(fields);
        final Map<String, Integer> asked = new HashMap<>();
        final FirstBody first = new FirstBody(
                (name, type) -> markers.forField(String.join(" ", create, name, salt)
                                + again(asked.merge(name, 1, Integer::sum)), type, "")
                        .stream()
                        .findFirst(),
                today,
                BodyValues.of(Field.typesOf(fields), model));
        for (final Field field : fields) {
            if (!dated(first, field) && !given(first, field, shared)) {
                marked(first, create, field);
            }
        }
        return settled(first, fields);
    }

    // Each field held equal to another sent the other's value; the fields with a format and the values sent kept
    private static FirstBody settled(final FirstBody first, final Collection<Field> fields) {
        first.rules().equalled(first.values()).forEach(first::copied);
        first.inSentPattern(fields.stream()
                .map(Field::getName)
                .filter(name -> first.rules().effectiveRule(name, RuleKind.FORMAT, first.values()).isPresent())
                .collect(Collectors.toSet()));
        first.values().forEach((name, value) -> first.rules().sent(name, value));
        return first;
    }

    // A field whose example is a date, or whose type is a date and has none: the run's date, written as its example
    private boolean dated(final FirstBody first, final Field field) {
        final Optional<String> pattern = field.getExample() == null && "date".equals(field.getType())
                ? Optional.of(ISO_DATE) : SentDates.patternOf(field.getExample());
        pattern.ifPresent(written -> first.dated(field.getName(), today, written));
        return pattern.isPresent();
    }

    // Its example; with none, true for a true-or-false field, and a plain value of its format for one a marker can't
    // hold, such as USD for a currency (see JavaTypes); none for a field a marker can hold, such as a UUID
    private static String exampleOf(final Field field) {
        if (field.getExample() != null) {
            return field.getExample();
        }
        if ("boolean".equals(field.getType())) {
            return "true";
        }
        return isMarked(field.getType()) ? null : JavaTypes.plainOf(field.getType()).orElse(null);
    }

    // A field's example, fitted to the limits the document gives it, as an example borrowed from a field of the same
    // name may be too long for this one; true for a true-or-false field with none, as a flag an application requires
    // is most often required to be set. An example another field shares is sent only if it is one of the values the
    // document lists for the field, as a marker can't be one of them
    private static boolean given(final FirstBody first, final Field field, final Set<String> shared) {
        final String example = exampleOf(field);
        final boolean given = example != null && (!shared.contains(example) || first.rules()
                .effectiveRule(field.getName(), RuleKind.ENUM, first.values())
                .filter(closed -> closed.getValues().contains(example))
                .isPresent());
        if (given) {
            first.example(field.getName(), first.rules().toSend(field.getName(), example, first.values())
                    .orElse(Fitted.of(example, Fit.UNMET)));
        }
        return given;
    }

    // A field's marker, fitted to the limits the document gives it; its example instead where the marker is outside
    // the field's pattern
    private void marked(final FirstBody first, final String create, final Field field) {
        if (isMarked(field.getType())) {
            markers.forField(create + " " + field.getName(), field.getType(), "").stream().findFirst()
                    .flatMap(marker -> first.rules().toSend(field.getName(), marker, first.values()))
                    .ifPresent(marker -> markedOrExample(first, field, marker));
        }
    }

    private static void markedOrExample(final FirstBody first, final Field field, final Fitted marker) {
        if (field.getExample() != null && !first.rules().meets(field.getName(), marker.getText(), first.values())) {
            first.example(field.getName(), Fitted.of(field.getExample(), Fit.AS_PROPOSED));
        } else {
            first.marker(field.getName(), marker);
        }
    }

    // Nothing the first time a field asks for a fresh marker; after that a count, so each later marker differs
    private static String again(final int asked) {
        return asked == 1 ? "" : " " + asked;
    }

    // Whether a field of the type is sent its marker: text, a number, or a format the Java types table marks
    private static boolean isMarked(final String type) {
        return MARKED_JSON_TYPES.contains(type) || JavaTypes.isMarked(type);
    }
}
