package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Each create's first try. Each field whose example is a date is sent the run's date, written as the example is, so a
 * row is never dated before a row made earlier in the run. Each other field with an example is sent it, true-or-false
 * fields too, as an example is the value most likely to be accepted. A text or number field with no example, or whose
 * example another field shares, is sent its marker, so the SQL shows the column its value reaches or is looked up by.
 * A list or an object with no example is left out until a failure names it.
 */
public final class FirstBodies {

    private static final String ISO_DATE = "yyyy-MM-dd";
    private static final List<String> MARKED_TYPES = Arrays.asList("string", "integer", "number");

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
     * @return its first try
     */
    public FirstBody of(final String create, final Collection<Field> fields) {
        final Set<String> shared = shared(fields);
        final Map<String, String> types = new HashMap<>();
        fields.forEach(field -> types.put(field.getName(), field.getType()));
        final FirstBody first = new FirstBody(name -> markers.forField(String.join(" ", create, name, salt),
                types.get(name), "").stream().findFirst(), today, types);
        for (final Field field : fields) {
            if (!dated(first, field) && !given(first, field, shared)) {
                marked(first, create, field);
            }
        }
        first.inSentPattern();
        return first;
    }

    // A field whose example is a date, or whose type is a date and has none: the run's date, written as its example
    private boolean dated(final FirstBody first, final Field field) {
        final Optional<String> pattern = field.getExample() == null && "date".equals(field.getType())
                ? Optional.of(ISO_DATE) : SentDates.patternOf(field.getExample());
        pattern.ifPresent(written -> first.dated(field.getName(), today, written));
        return pattern.isPresent();
    }

    // A field's example; true for a true-or-false field with none, as a flag an application requires is most often
    // required to be set
    private static boolean given(final FirstBody first, final Field field, final Set<String> shared) {
        final String example = field.getExample() == null && "boolean".equals(field.getType()) ? "true"
                : field.getExample();
        final boolean given = example != null && !shared.contains(example);
        if (given) {
            first.example(field.getName(), example);
        }
        return given;
    }

    private void marked(final FirstBody first, final String create, final Field field) {
        if (MARKED_TYPES.contains(field.getType())) {
            markers.forField(create + " " + field.getName(), field.getType(), "").stream().findFirst()
                    .ifPresent(marker -> first.marker(field.getName(), marker));
        }
    }

    // Whether a field is sent its marker rather than its example: a text or number field whose example another field
    // gives, as the SQL couldn't tie the value to one of them
    static boolean marksInstead(final Field field, final Collection<Field> fields) {
        return MARKED_TYPES.contains(field.getType()) && shared(fields).contains(field.getExample());
    }

    // The examples two fields or more give
    private static Set<String> shared(final Collection<Field> fields) {
        final Set<String> seen = new HashSet<>();
        return fields.stream().map(Field::getExample).filter(Objects::nonNull).filter(example -> !seen.add(example))
                .collect(Collectors.toSet());
    }
}
