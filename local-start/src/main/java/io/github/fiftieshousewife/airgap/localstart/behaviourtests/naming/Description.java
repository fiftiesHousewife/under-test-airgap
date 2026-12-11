package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// A behaviour's test in words: what it does, its operation of two words or more with its verb as the -ing form
// (creating an accounting closure), since one word such as login may not be a verb; else its method and path as a
// sentence (see PathSentences); what it sent that tells it apart (see Differences); and how it went: "creating an
// accounting closure with closing date 2000-01-01 succeeds", or "redirects". Its method's name is the same in camel
// case, without the values.
public final class Description {

    private static final int REDIRECT = 300;
    private static final Pattern NOT_IN_A_NAME = Pattern.compile("[^A-Za-z0-9]+");

    private Description() {
    }

    // reference: the values of the class's request that succeeded, if one did
    public static String displayed(final Map<?, ?> behaviour, final Optional<Map<String, String>> reference,
            final String path) {
        return action(behaviour, path) + new Differences(behaviour, true).from(reference) + " "
                + outcome(Values.number(behaviour, "status", 0));
    }

    static String named(final Map<?, ?> behaviour, final Optional<Map<String, String>> reference,
            final String path) {
        final String said = action(behaviour, path) + new Differences(behaviour, false).from(reference) + " "
                + outcome(Values.number(behaviour, "status", 0));
        final String[] words = NOT_IN_A_NAME.split(said.replace("n't", " not"));
        return words[0] + capitalised(String.join(" ", Arrays.copyOfRange(words, 1, words.length)));
    }

    // Text as a Java name can hold it, each run of letters and digits a word starting with a capital: first-name gives
    // FirstName
    public static String capitalised(final String text) {
        return Arrays.stream(NOT_IN_A_NAME.split(text)).filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining());
    }

    private static String action(final Map<?, ?> behaviour, final String path) {
        final String operation = Values.text(behaviour, "operation", "");
        if (Subject.isAName(Words.of(operation)) && Words.spoken(operation).indexOf(' ') > 0) {
            return asDoing(Words.spoken(operation), false);
        }
        return asDoing(Words.spoken(PathSentences.of(Values.text(behaviour, "method", "GET"), path)), true);
    }

    // The words with their first, a verb, as the -ing form; from the third person if thirdPerson
    private static String asDoing(final String words, final boolean thirdPerson) {
        final int space = words.indexOf(' ');
        final String verb = space < 0 ? words : words.substring(0, space);
        return Verbs.ing(thirdPerson ? Verbs.base(verb) : verb) + (space < 0 ? "" : words.substring(space));
    }

    private static String outcome(final int status) {
        return status < REDIRECT ? "succeeds" : "redirects";
    }
}
