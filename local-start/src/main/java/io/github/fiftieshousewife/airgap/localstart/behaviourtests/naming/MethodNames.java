package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// The test methods' names in one class, each a sentence for its behaviour's outcome. A success says what the
// operation does, from its summary or handler (placesTheOrder, processesUpdateOwnerForm), else its method and path
// as a sentence (see PathSentences: showsTheFormForANewPet); a failure says how (isRejectedWithoutName,
// isRejectedForItsDateOfBirth, isNotFound, failsWithAServerError). Two alike are told apart by the names of the
// values they send, then by a word, never a number.
public final class MethodNames {

    private static final Pattern NOT_A_WORD = Pattern.compile("[^A-Za-z0-9]+");
    private static final Pattern BEFORE_CAPITAL = Pattern.compile("(?=[A-Z])");

    private static final Pattern ARTICLE = Pattern.compile("an?", Pattern.CASE_INSENSITIVE);
    private static final Pattern SIBILANT = Pattern.compile(".*(s|sh|ch|x|z)");
    private static final Pattern CONSONANT_Y = Pattern.compile(".*[^aeiou]y");
    private final Set<String> taken = new HashSet<>();

    public String of(final Map<?, ?> behaviour, final String path) {
        final String outcome = Outcomes.of(behaviour);
        final String base = outcome.isEmpty() ? doing(behaviour, path) : outcome;
        final String unique = taken.contains(base) ? base + Outcomes.sending(behaviour) : base;
        int again = 0;
        while (taken.contains(again(unique, again))) {
            again++;
        }
        taken.add(again(unique, again));
        return again(unique, again);
    }

    private static String again(final String name, final int times) {
        return name + String.join("", Collections.nCopies(times, "Again"));
    }

    // What a success does: its operation as a sentence in the third person, else its method and path
    private static String doing(final Map<?, ?> behaviour, final String path) {
        final String operation = Values.text(behaviour, "operation", "");
        if (!Subject.isAName(Words.of(operation))) {
            return PathSentences.of(Values.text(behaviour, "method", "GET"), path);
        }
        final String[] words = NOT_A_WORD.split(String.join(" ", BEFORE_CAPITAL.split(operation)).trim());
        final StringBuilder sentence = new StringBuilder(verbOf(words[0]));
        for (int at = 1; at < words.length; at++) {
            sentence.append(ARTICLE.matcher(words[at]).matches() ? "The" : Words.of(words[at]));
        }
        return sentence.toString();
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
