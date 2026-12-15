package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The words of one sentence of a failure, a name in snake case such as payment_allocation read in camel case, and those
// it quotes, as `name` or 'name', or names after a word such as
// "parameter", as "The parameter id is not supported" names id
final class SentenceWords {

    private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern QUOTED = Pattern.compile("[`'\"]([A-Za-z_][A-Za-z0-9_]*)[`'\"]");
    private static final Pattern CODE_NAME = Pattern.compile("[A-Za-z][a-z]*[A-Z0-9_].*");

    private static final Set<String> NAMERS = new HashSet<>(Arrays.asList("parameter", "field", "property"));

    private final List<String> words = new ArrayList<>();
    private final Set<String> quoted = new HashSet<>();

    SentenceWords(final String sentence) {
        final Matcher word = WORD.matcher(sentence);
        while (word.find()) {
            words.add(camelCase(word.group()));
        }
        for (int at = 1; at + 1 < words.size(); at++) {
            if (labelsAValue(at)) {
                words.set(at, "");
            }
        }
        final Matcher quote = QUOTED.matcher(sentence);
        while (quote.find()) {
            quoted.add(quote.group(1));
        }
        namesAfterNamers();
    }

    // Each word after one such as "parameter", taken as a name as a quoted one is
    private void namesAfterNamers() {
        for (int at = 1; at < words.size(); at++) {
            if (NAMERS.contains(words.get(at - 1).toLowerCase(Locale.ROOT))) {
                quoted.add(words.get(at));
            }
        }
    }

    // payment_allocation as paymentAllocation; any other word as it is
    private static String camelCase(final String word) {
        if (!isSnakeCase(word)) {
            return word;
        }
        final String[] parts = word.split("_");
        final StringBuilder joined = new StringBuilder(parts[0]);
        Arrays.stream(parts).skip(1).forEach(part -> joined.append(part.substring(0, 1).toUpperCase(Locale.ROOT))
                .append(part.substring(1)));
        return joined.toString();
    }

    private static boolean isSnakeCase(final String word) {
        return word.indexOf('_') > 0 && !word.endsWith("_") && !word.contains("__")
                && word.chars().noneMatch(Character::isUpperCase);
    }

    List<String> all() {
        return words;
    }

    // Whether the word at this place gives another thing's value, as "a code with name AssetAccountTags" does: after
    // "with", before a word starting with a capital. It is kept as no word, so it names no field
    private boolean labelsAValue(final int at) {
        return String.CASE_INSENSITIVE_ORDER.compare("with", words.get(at - 1)) == 0
                && Character.isUpperCase(words.get(at + 1).charAt(0));
    }

    // Whether the word can name a nested field by its last part: written as a name is, in camel case or with a digit
    // or an underscore, or quoted, as a plain word such as "value" is most often only English
    boolean namesALastPart(final String word) {
        return CODE_NAME.matcher(word).matches() || quoted.contains(word);
    }
}
