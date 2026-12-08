package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values a field is sent that come from no response: the settings' value for it, by its name or, nested in a body,
// its own name; its markers (see UniqueValueMarkers), by its type from the API document or the page's input; and the
// plain fillers for its type, made-up text, a number and a date. Password inputs of one form are sent one value, so a
// form that checks a password is typed twice gets the same. And, until the registry of ids by table replaces it, the
// names a response may give a field's value under: its own, its last part, and id for one whose last word is id.
public final class FieldNames {

    static final List<String> FILLERS = Arrays.asList("airgap", "1", "2000-01-01");
    private static final Pattern WHOLE = Pattern.compile("\\d++");

    private FieldNames() {
    }

    // The values to try when nothing better is known, for a field of the type: text for text or a type not given
    static List<String> fillersFor(final String type) {
        if ("integer".equals(type) || "number".equals(type)) {
            return Collections.singletonList("1");
        }
        return "boolean".equals(type) ? Arrays.asList("true", "false") : FILLERS;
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

    // Gives each password input after the first the first's value, but the one this try changes
    static void paired(final Map<String, String> values, final Route route, final String changed) {
        final List<String> passwords = values.keySet().stream().filter(name -> "password".equals(route.inputOf(name)))
                .collect(Collectors.toList());
        passwords.stream().skip(1).filter(name -> !name.equals(changed))
                .forEach(name -> values.put(name, values.get(passwords.get(0))));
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
