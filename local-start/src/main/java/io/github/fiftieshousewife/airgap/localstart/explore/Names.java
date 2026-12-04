package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The words of a name, as an application writes it: split at a change of case (passwordConfirm), between letters and
// digits (password2), and at anything else (confirm_email, /user-delete.jsp); so a word is matched whole, and add is
// not found in address, nor ban in bank. And the field a field confirms, by its name: the other's, with a word such
// as confirm, repeat or again, or a 2, added. A form that checks the two match acts only when they do.
final class Names {

    private static final Pattern BOUNDARY = Pattern.compile(
            "(?<=\\p{Ll})(?=\\p{Lu})|(?<=\\p{L})(?=\\p{N})|(?<=\\p{N})(?=\\p{L})|[^\\p{L}\\p{N}]+");
    private static final Set<String> CONFIRMING_WORDS = new HashSet<>(Arrays.asList("confirm", "confirmation", "repeat",
            "again", "verify", "retype", "2"));

    private static final Set<String> NOT_FOR_SETTINGS = new HashSet<>(Arrays.asList("delete", "del", "remove", "lock",
            "disable", "ban", "kick", "purge", "drop", "destroy", "create", "add", "new", "insert", "register",
            "signup"));

    private static final Set<String> DESTROYING = new HashSet<>(Arrays.asList("delete", "del", "remove", "purge", "drop",
            "destroy", "clear", "erase", "wipe"));

    private static final String[][] HINTS = {{"phone", "0123456789"}, {"tel", "0123456789"},
        {"mail", "airgap@example.invalid"}, {"zip", "12345"}, {"post", "12345"}, {"date", "2000-01-01"},
        {"birth", "2000-01-01"}};

    private Names() {
    }

    // Its words, in lower case
    static List<String> words(final String name) {
        return Arrays.stream(BOUNDARY.split(name)).filter(word -> !word.isEmpty())
                .map(word -> word.toLowerCase(Locale.ROOT)).collect(Collectors.toList());
    }

    // Whether any of its words is one of these
    static boolean saysAny(final String name, final Set<String> these) {
        return words(name).stream().anyMatch(these::contains);
    }

    // Whether a word of a route's path or its button says it deletes, removes, locks or creates, adds or the like: a
    // request the settings' values, a login's, are not for, as it would delete or lock out the explorer's user, or make
    // it again
    static boolean notForSettings(final Route route) {
        return saysAny(route.getUrl().getPath() + " " + route.getButton(), NOT_FOR_SETTINGS);
    }

    // Whether a word of a route's path or its button says it deletes, removes, clears or the like
    static boolean destroys(final Route route) {
        return saysAny(route.getUrl().getPath() + " " + route.getButton(), DESTROYING);
    }

    // Gives each field confirming another the other's value, but the one this try changes
    static void copyConfirmed(final Map<String, String> values, final String changed) {
        final Map<String, String> confirmed = new HashMap<>();
        values.keySet().stream().filter(name -> !saysAny(name, CONFIRMING_WORDS))
                .forEach(name -> confirmed.put(confirming(name), name));
        values.replaceAll((name, value) -> {
            final String other = confirmed.get(confirming(name));
            return other == null || other.equals(name) || name.equals(changed) ? value : values.get(other);
        });
    }

    // The words of the name a field confirms, joined: its own, if it confirms none
    private static String confirming(final String name) {
        return words(name).stream().filter(word -> !CONFIRMING_WORDS.contains(word)).collect(Collectors.joining(" "));
    }

    // A value a field's name suggests a form will take: a telephone's ten digits, an email address, a postcode, a date
    static List<String> hinted(final String field) {
        final String name = field.toLowerCase(Locale.ROOT);
        return Arrays.stream(HINTS).filter(hint -> name.contains(hint[0])).map(hint -> hint[1])
                .collect(Collectors.toList());
    }

    // Names a field's value may have been answered under: its own, its last part (staff.id: id), and id for one
    // ending in it (decidedzoneId)
    static List<String> alike(final String field) {
        final String name = field.toLowerCase(Locale.ROOT);
        final String last = name.substring(name.lastIndexOf('.') + 1);
        return last.endsWith("id") ? Arrays.asList(name, last, "id") : Arrays.asList(name, last);
    }
}
