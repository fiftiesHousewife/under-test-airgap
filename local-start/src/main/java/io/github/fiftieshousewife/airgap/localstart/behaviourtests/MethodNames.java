package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

// The test methods' names in one class, each a sentence for what its behaviour does: the request's method as a verb
// and its path in words, getsOwnersNew, then how it went if not a success, AndIsNotFound. Two behaviours with the same
// name are told apart by the names of the values they send, then by those values, then by a word, never a number.
final class MethodNames {

    private static final List<String> AGAIN = Arrays.asList("Again", "AThirdTime", "AFourthTime", "AFifthTime",
            "ASixthTime", "ASeventhTime", "AnEighthTime", "ANinthTime", "ATenthTime");

    private static final int MOST_LETTERS_OF_A_VALUE = 20;
    private static final int MOST_LETTERS_OF_VALUES = 40;

    private final Set<String> taken = new HashSet<>();

    String of(final Map<?, ?> behaviour) {
        final String sentence = verbOf(Values.text(behaviour, "method", "GET")) + pathOf(behaviour);
        final String outcome = Statuses.outcome(Values.number(behaviour, "status", 0));
        final String name = Stream.concat(toldApartBy(behaviour).stream().map(told -> sentence + told + outcome),
                Stream.iterate(sentence + outcome + "Again", again -> again + "Again"))
                .filter(candidate -> !taken.contains(candidate)).findFirst().orElseThrow(IllegalStateException::new);
        taken.add(name);
        return name;
    }

    private static String pathOf(final Map<?, ?> behaviour) {
        final String path = Words.ofPath(Values.text(behaviour, "address", "/"));
        return path.isEmpty() ? "TheRoot" : path;
    }

    // Nothing, then the values' names, then their names and values, then a word for each time again
    private static List<String> toldApartBy(final Map<?, ?> behaviour) {
        final List<String> names = new ArrayList<>(Values.texts(behaviour, "given"));
        final StringBuilder valued = new StringBuilder();
        Values.map(behaviour, "values").forEach((name, value) -> {
            names.add(String.valueOf(name));
            valued.append(Words.of(String.valueOf(name)))
                    .append(shortened(Words.of(String.valueOf(value)), MOST_LETTERS_OF_A_VALUE));
        });
        final List<String> told = new ArrayList<>(Arrays.asList("", withNames(names),
                "With" + shortened(valued.toString(), MOST_LETTERS_OF_VALUES)));
        AGAIN.forEach(word -> told.add(withNames(names) + word));
        return told;
    }

    // A value's words in a name, cut short: a value can be as long as a search box takes
    private static String shortened(final String words, final int most) {
        return words.substring(0, Math.min(words.length(), most));
    }

    private static String withNames(final List<String> names) {
        final StringBuilder with = new StringBuilder(names.isEmpty() ? "" : "With");
        names.forEach(name -> with.append(with.length() > "With".length() ? "And" : "").append(Words.of(name)));
        return with.toString();
    }

    private static String verbOf(final String method) {
        final String lower = method.toLowerCase(Locale.ROOT);
        return lower.endsWith("h") ? lower + "es" : lower + "s";
    }
}
