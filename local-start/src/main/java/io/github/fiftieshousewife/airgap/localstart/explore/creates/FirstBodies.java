package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Each create's first try. Each text or number field is sent its marker, so the SQL shows the column each value
 * reaches or is looked up by. Each field whose example is a date is sent the run's date, written as the example is,
 * so a row is never dated before a row made earlier in the run. A field of any other type, true or false, a list or an
 * object, is left out until a failure mentions it.
 */
public final class FirstBodies {

    private static final List<String> MARKED = Arrays.asList("string", "integer", "number");

    private final UniqueValueMarkers markers;
    private final LocalDate today;

    /**
     * @param markers the run's markers, so each field's marker is unique in the run
     * @param today the run's date
     */
    public FirstBodies(final UniqueValueMarkers markers, final LocalDate today) {
        this.markers = markers;
        this.today = today;
    }

    /**
     * @param create the create, such as {@code POST /loans}, so its fields' markers are its own
     * @param fields the fields the API document lists for its body
     * @return its first try
     */
    public FirstBody of(final String create, final Collection<Field> fields) {
        final FirstBody first = new FirstBody();
        fields.stream().filter(field -> MARKED.contains(field.getType())).forEach(field -> first.add(field,
                SentDates.patternOf(field.getExample()), markers.forField(create + " " + field.getName(),
                        field.getType(), "")));
        first.dated(today);
        return first;
    }
}
