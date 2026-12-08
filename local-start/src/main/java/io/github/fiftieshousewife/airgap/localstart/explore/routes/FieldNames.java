package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.Markers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a field's name says of the value it takes, word by word (see Words): a value a form of that kind accepts (a
// telephone number, an email address, a postcode, a date); the names an answer may give its value under (its own, its
// last part, and id for one whose last word is id); and the field it confirms, if it does: another's name with a word
// such as confirm, repeat or again added, or a 2 for a secret or an email address (password2), which a form checks
// matches it. Two fields confirming the same name are left alone. A date's format (dateFormat) is the pattern of the
// dates the explorer sends, yyyy-MM-dd, ahead of any the document gives, since an API reads every date in a body by
// it. And, when nothing better is known, its marker, then made-up text, a number and a date.
public final class FieldNames {

    static final List<String> FILLERS = Arrays.asList("airgap", "1", "2000-01-01");
    static final String DATE_PATTERN = "yyyy-MM-dd";
    private static final Pattern UNIQUE = Pattern.compile("(?i)(name|external_?id)$");
    private static final int RADIX = 36;
    private static final Set<String> CONFIRMING = new HashSet<>(Arrays.asList("confirm", "confirmation", "repeat",
            "again", "verify", "retype"));
    private static final Set<String> CONFIRMED_BY_A_2 = new HashSet<>(Arrays.asList("password", "passwd", "pwd", "pass",
            "pin", "secret", "email", "mail"));
    private static final Map<String, String> HINTS = new LinkedHashMap<>();

    static {
        Arrays.asList("phone", "telephone", "tel", "mobile", "fax").forEach(word -> HINTS.put(word, "0123456789"));
        Arrays.asList("email", "mail").forEach(word -> HINTS.put(word, "airgap@example.invalid"));
        Arrays.asList("zip", "postcode", "postal").forEach(word -> HINTS.put(word, "12345"));
        Arrays.asList("date", "birthday", "birth", "dob").forEach(word -> HINTS.put(word, "2000-01-01"));
    }

    private FieldNames() {
    }

    // The values to try when nothing better is known, for a field of the type: text for text or a type not given
    static List<String> fillersFor(final String type) {
        if ("integer".equals(type) || "number".equals(type)) {
            return Collections.singletonList("1");
        }
        return "boolean".equals(type) ? Arrays.asList("true", "false") : FILLERS;
    }

    // Its marker (see Markers), then the fillers for its type; field names the endpoint too, so each gets its own
    static List<String> fillersFor(final String type, final Markers markers, final String field) {
        final List<String> fillers = new ArrayList<>(markers.forField(field, type));
        fillers.addAll(fillersFor(type));
        return fillers;
    }

    // Each name and external id made unique to the create, by a suffix of its count, so a second create of a row whose
    // name or external id must be unique is not rejected for the first; none the settings give, such as a login's
    static void madeUnique(final Map<String, String> values, final Map<String, String> settings, final int count) {
        values.replaceAll((name, value) -> isMadeUnique(name, value, settings) ? value + Integer.toString(count, RADIX)
                : value);
    }

    private static boolean isMadeUnique(final String name, final String value, final Map<String, String> settings) {
        return UNIQUE.matcher(name).find() && !value.isEmpty() && !Markers.isMarker(value)
                && !setFor(settings, name).filter(value::equals).isPresent();
    }

    // The value the explore settings give a field, by its name, or by its own name if nested in a body, as
    // charges.locale takes the settings' locale
    static Optional<String> setFor(final Map<String, String> settings, final String field) {
        final String own = field.substring(field.lastIndexOf('.') + 1);
        return Optional.ofNullable(settings.containsKey(field) ? settings.get(field) : settings.get(own));
    }

    // Whether the explorer made the value up to try an edge, so it is safe to show, as no setting nor page gave it
    public static boolean isEdge(final String value) {
        return FILLERS.contains(value) || Markers.isMarker(value);
    }

    static List<String> hinted(final String field) {
        final List<String> pattern = patternOf(field);
        return !pattern.isEmpty() ? pattern : Words.of(field).stream().filter(HINTS::containsKey).map(HINTS::get)
                .distinct().collect(Collectors.toList());
    }

    // The pattern of the explorer's dates for a field naming a date's format, else none
    static List<String> patternOf(final String field) {
        final List<String> words = Words.of(field);
        final boolean dateFormat = words.size() > 1 && "format".equals(words.get(words.size() - 1))
                && words.contains("date");
        return dateFormat ? Collections.singletonList(DATE_PATTERN) : Collections.<String>emptyList();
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

    // Gives each field confirming another the other's value, but the one this try changes
    static void copyConfirmed(final Map<String, String> values, final String changed) {
        final Map<String, String> confirmed = confirmedByWords(values);
        values.replaceAll((name, value) -> {
            final String other = confirms(name) == null ? null : confirmed.get(confirms(name));
            return other == null || name.equals(changed) ? value : values.get(other);
        });
    }

    // A field's name by its words, for each field that confirms none, but words two fields share
    private static Map<String, String> confirmedByWords(final Map<String, String> values) {
        final Map<String, String> confirmed = new HashMap<>();
        final Set<String> twice = new HashSet<>();
        values.keySet().stream().filter(name -> confirms(name) == null).forEach(name -> {
            final String words = String.join(" ", Words.of(name));
            if (confirmed.put(words, name) != null) {
                twice.add(words);
            }
        });
        twice.forEach(confirmed::remove);
        return confirmed;
    }

    // The words of the name a field confirms, joined; null if it confirms none
    private static String confirms(final String name) {
        final List<String> words = new ArrayList<>(Words.of(name));
        if (words.removeIf(CONFIRMING::contains)) {
            return String.join(" ", words);
        }
        return isASecretsSecond(words) ? String.join(" ", words.subList(0, words.size() - 1)) : null;
    }

    // Whether the words end in a 2 after a secret's or an email address's (password2, email2)
    private static boolean isASecretsSecond(final List<String> words) {
        return words.size() > 1 && "2".equals(words.get(words.size() - 1))
                && words.stream().anyMatch(CONFIRMED_BY_A_2::contains);
    }
}
