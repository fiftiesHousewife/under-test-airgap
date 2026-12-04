package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// A field that confirms another, by its name: the other's name with a word such as confirm, repeat or again, or a 2,
// added (passwordConfirm, confirm_email, password2). A form that checks the two match acts only when they do.
final class Confirmations {

    private static final Pattern CONFIRMING = Pattern.compile("confirm(?:ation)?|repeat|again|verify|retype|2$");
    private static final Pattern SEPARATORS = Pattern.compile("[^a-z0-9]");

    private Confirmations() {
    }

    // Gives each field confirming another the other's value, but the one this try changes
    static void copy(final Map<String, String> values, final String changed) {
        final Map<String, String> confirmed = new HashMap<>();
        values.keySet().stream().filter(name -> plain(name).equals(confirming(name)))
                .forEach(name -> confirmed.put(plain(name), name));
        values.replaceAll((name, value) -> {
            final String other = confirmed.get(confirming(name));
            return other == null || other.equals(name) || name.equals(changed) ? value : values.get(other);
        });
    }

    // The name a field confirms, made plain: its own, if it confirms none
    private static String confirming(final String name) {
        return CONFIRMING.matcher(plain(name)).replaceAll("");
    }

    private static String plain(final String name) {
        return SEPARATORS.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
    }
}
