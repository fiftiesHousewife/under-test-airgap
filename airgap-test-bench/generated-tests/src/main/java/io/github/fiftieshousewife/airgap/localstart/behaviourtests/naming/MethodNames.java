package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

// The test methods' names in one class, each its description in camel case, without the values it sent (see
// Description): creatingAnAccountingClosureWithClosingDateIsRejectedAsABadRequest. Two alike are told apart by a
// word, never a number.
public final class MethodNames {

    private static final Pattern SIBILANT = Pattern.compile(".*(s|sh|ch|x|z)");
    private static final Pattern CONSONANT_Y = Pattern.compile(".*[^aeiou]y");
    private final Set<String> taken = new HashSet<>();
    private final Optional<Map<String, String>> reference;

    // reference: the values of the class's request that succeeded, if one did
    public MethodNames(final Optional<Map<String, String>> reference) {
        this.reference = reference;
    }

    public String of(final Map<?, ?> behaviour, final String path) {
        final String base = Description.named(behaviour, reference, path);
        int again = 0;
        while (taken.contains(again(base, again))) {
            again++;
        }
        taken.add(again(base, again));
        return again(base, again);
    }

    private static String again(final String name, final int times) {
        return name + String.join("", Collections.nCopies(times, "Again"));
    }

    // The words a display name adds for a method name this class gave with Again, once for each
    public static String againIn(final String name) {
        int times = 0;
        while (name.endsWith(again("", times + 1))) {
            times++;
        }
        return String.join("", Collections.nCopies(times, " again"));
    }

    // A verb in the third person: get as gets, search as searches, apply as applies
    static String verbOf(final String verb) {
        final String lower = verb.toLowerCase(Locale.ROOT);
        if (SIBILANT.matcher(lower).matches()) {
            return lower + "es";
        }
        return CONSONANT_Y.matcher(lower).matches() ? lower.substring(0, lower.length() - 1) + "ies" : lower + "s";
    }
}
