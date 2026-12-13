package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The words of one sentence of a failure, and those it quotes, as `name` or 'name'
final class SentenceWords {

    private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern QUOTED = Pattern.compile("[`'\"]([A-Za-z_][A-Za-z0-9_]*)[`'\"]");
    private static final Pattern CODE_NAME = Pattern.compile("[A-Za-z][a-z]*[A-Z0-9_].*");

    private final List<String> words = new ArrayList<>();
    private final Set<String> quoted = new HashSet<>();

    SentenceWords(final String sentence) {
        final Matcher word = WORD.matcher(sentence);
        while (word.find()) {
            words.add(word.group());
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
    }

    List<String> all() {
        return words;
    }

    // Whether the word at this place gives another thing's value, as "a code with name AssetAccountTags" does: after
    // "with", before a word starting with a capital. It is kept as no word, so it names no field
    private boolean labelsAValue(final int at) {
        return "with".equals(words.get(at - 1).toLowerCase(Locale.ROOT))
                && Character.isUpperCase(words.get(at + 1).charAt(0));
    }

    // Whether the word can name a nested field by its last part: written as a name is, in camel case or with a digit
    // or an underscore, or quoted, as a plain word such as "value" is most often only English
    boolean namesALastPart(final String word) {
        return CODE_NAME.matcher(word).matches() || quoted.contains(word);
    }
}
