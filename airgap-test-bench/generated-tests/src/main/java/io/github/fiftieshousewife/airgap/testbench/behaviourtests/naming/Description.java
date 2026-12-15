package io.github.fiftieshousewife.airgap.testbench.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// A behaviour's test in words: what it does, its operation of two words or more with its verb as the -ing form
// (creating an accounting closure), since one word such as login may not be a verb; else its method and path as a
// sentence (see PathSentences); what it sent that tells it apart (see Differences); and, for one that succeeded, the
// rows it wrote and the tables it wrote them to (see Effects): "putting labels by id updates a row in the label
// table"; else how it went: "creating an accounting closure with closing date 2000-01-01 succeeds", "redirects", or,
// for a server error, "responds with a client error", or "succeeds" where the request was one to take.
// Its method's name is the same in camel case, without the values.
public final class Description {

    private static final int REDIRECT = 300;
    private static final Pattern NOT_IN_A_NAME = Pattern.compile("[^A-Za-z0-9]+");

    private Description() {
    }

    // reference: the values of the class's request that succeeded, if one did
    public static String displayed(final Map<?, ?> behaviour, final Optional<Map<String, String>> reference,
            final String path) {
        return action(behaviour, path) + result(behaviour, new Differences(behaviour, true).from(reference));
    }

    static String named(final Map<?, ?> behaviour, final Optional<Map<String, String>> reference,
            final String path) {
        final String said = action(behaviour, path) + result(behaviour, new Differences(behaviour, false)
                .from(reference));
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

    // What it sent that tells it apart, then what the request wrote, for one that succeeded and whose statements
    // were kept (see Effects), else how it went
    private static String result(final Map<?, ?> behaviour, final String differences) {
        final int status = Values.number(behaviour, "status", 0);
        final String effects = status < REDIRECT ? Effects.of(behaviour) : "";
        return differences + " " + (effects.isEmpty() ? outcome(status, ServerErrorTests.expectsSuccess(behaviour))
                : effects);
    }

    // A server error's test expects the 4xx or 2xx the application should have responded with (see ServerErrorTests)
    private static String outcome(final int status, final boolean shouldSucceed) {
        if (status / 100 == 5 && !shouldSucceed) {
            return "responds with a client error";
        }
        return shouldSucceed || status < REDIRECT ? "succeeds" : "redirects";
    }
}
