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
}
