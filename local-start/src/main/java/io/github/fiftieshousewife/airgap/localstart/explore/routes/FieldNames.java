package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values a field is sent that come from no response: the settings' value for it, by its name or, nested in a body,
// its own name; its markers (see UniqueValueMarkers), by its type from the API document or the page's input; and the
// plain fillers for its type, made-up text, a number and a date. Password inputs of one form are sent one value, so a
// form that checks a password is typed twice gets the same. And, until the registry of ids by table replaces it, the
// names a response may give a field's value under: its own, its last part, and id for one whose last word is id. A
// value is sent only where the field's type can hold it.
public final class FieldNames {

    static final List<String> FILLERS = Arrays.asList("airgap", "1", "2000-01-01");
    private static final Pattern WHOLE = Pattern.compile("\\d++");
    private static final Map<String, Pattern> FORMS = new HashMap<>();
    private static final List<String> CONFIRMED = Arrays.asList("password", "email");

    static {
        FORMS.put("integer", Pattern.compile("-?\\d++"));
        FORMS.put("number", Pattern.compile("-?\\d++(?:\\.\\d++)?"));
        FORMS.put("boolean", Pattern.compile("true|false"));
        FORMS.put("uuid", Pattern.compile("(?i)[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}"));
    }

    private FieldNames() {
    }

    // The values the field's type can hold, in order: for an integer, a number or a boolean, only those written as one,
    // so a value seen in a response under a name alike, such as a commit's id, isn't sent to a numeric id
    static List<String> fitting(final Route route, final String name, final Collection<String> values) {
        final Pattern form = FORMS.get(typeOf(route, name));
        return values.stream().filter(value -> form == null || form.matcher(value).matches())
                .collect(Collectors.toList());
    }

    // The values to try when nothing better is known, for a field of the type: text for text or a type not given
    static List<String> fillersFor(final String type) {
        if ("integer".equals(type) || "number".equals(type)) {
            return Collections.singletonList("1");
        }
        return "boolean".equals(type) ? Arrays.asList("true", "false") : FILLERS;
    }

    // Its markers, then the fillers for its type
    static List<String> markersThenFillers(final Route route, final String name, final UniqueValueMarkers markers) {
        final List<String> fillers = new ArrayList<>(markersOf(route, name, markers));
        fillers.addAll(fillersFor(typeOf(route, name)));
        return fillers;
    }

    // The values offered the field, then those the API document allows it, if it describes the route
    static Set<String> allowed(final Route route, final String name, final Set<String> offered) {
        final Set<String> values = new LinkedHashSet<>(offered);
        values.addAll(route.getOperation() == null ? Collections.emptyList() : route.getOperation().allowedOf(name));
        return values;
    }

    // Whether the field is a part of the path of an operation an API document describes
    static boolean isInPath(final Route route, final String name) {
        return route.getOperation() != null && route.getOperation().isInPath(name);
    }

    // The field's type: the API document's, else the page's input's, else empty
    static String typeOf(final Route route, final String name) {
        return route.getOperation() == null ? route.inputOf(name) : route.getOperation().typeOf(name);
    }

    // Its markers, unique to the endpoint and field in the run
    static List<String> markersOf(final Route route, final String name, final UniqueValueMarkers markers) {
        return markers.forField(route.key() + " " + name, typeOf(route, name), route.getFields().get(name));
    }

    // Whether the value is a whole number, as an id in a path most often is
    static boolean isWhole(final String value) {
        return WHOLE.matcher(value).matches();
    }

    // The value the explore settings give a field, by its name, or by its own name if nested in a body, as
    // charges.locale takes the settings' locale
    static Optional<String> setFor(final Map<String, String> settings, final String field) {
        final String own = field.substring(field.lastIndexOf('.') + 1);
        return Optional.ofNullable(settings.containsKey(field) ? settings.get(field) : settings.get(own));
    }

    // Whether the explorer made the value up, so it is safe to show, as no setting nor page gave it
    public static boolean isEdge(final String value) {
        return FILLERS.contains(value) || UniqueValueMarkers.isMarker(value);
    }

    // A form's last password input, and its last email input, take the value of the one before it of that type, as a
    // confirming input does, unless this try changes it: a change of password's current, new and confirming inputs
    // then send the current password and one new one. Each date is written in a date pattern the request sends
    static void paired(final Map<String, String> values, final Route route, final String changed) {
        for (final String type : CONFIRMED) {
            final List<String> inputs = values.keySet().stream().filter(name -> type.equals(route.inputOf(name)))
                    .collect(Collectors.toList());
            final String last = inputs.isEmpty() ? null : inputs.get(inputs.size() - 1);
            if (inputs.size() > 1 && !last.equals(changed)) {
                values.put(last, values.get(inputs.get(inputs.size() - 2)));
            }
        }
        SentDates.inSentPattern(values);
    }

    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Names are matched in any case, so that more"
            + " values are offered, never fewer")
    static List<String> alike(final String field) {
        final List<String> words = Words.of(field);
        final List<String> names = new ArrayList<>(Arrays.asList(field.toLowerCase(Locale.ROOT),
                field.substring(field.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)));
        if (!words.isEmpty() && "id".equals(words.get(words.size() - 1))) {
            names.add("id");
        }
        return names;
    }
}
