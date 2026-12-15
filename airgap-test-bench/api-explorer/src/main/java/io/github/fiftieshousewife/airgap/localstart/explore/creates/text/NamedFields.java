package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import io.github.fiftieshousewife.airgap.localstart.words.NameWords;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// The fields a sentence's words name from one word on (see FailureText): by name, by a nested name's last part, by
// the words a name is made of, or by a list's name in the singular
final class NamedFields {

    private static final List<String> PLURALS = Arrays.asList("s", "es");

    private NamedFields() {
    }

    // The fields the words from this one on name: by name, as `officeId`, alone if a field has it; by a name holding
    // others, as `datatables`; by a nested name's last part, written or quoted; or by a name's words, as "Office ID".
    // Else those whose leading words they spell out. None for a word labelling another thing's value (SentenceWords)
    static Set<String> at(final SentenceWords words, final int at, final Collection<String> names) {
        final String word = words.all().get(at);
        final Set<String> named = names.contains(word) ? Collections.singleton(word) : names.stream()
                .filter(name -> namedBy(name, word) || lastPartOrSpelled(words, at, name))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return named.isEmpty() ? leadingSpelledOut(words.all(), at, names) : named;
    }

    private static boolean lastPartOrSpelled(final SentenceWords words, final int at, final String name) {
        final String word = words.all().get(at);
        return name.endsWith("." + word) && words.namesALastPart(word)
                || spelledOut(name, words.all(), at) == NameWords.of(name).size();
    }

    // The fields whose leading words, two at least and more than half of them, the words from this one on spell out
    private static Set<String> leadingSpelledOut(final List<String> words, final int at,
            final Collection<String> names) {
        return names.stream().filter(name -> {
            final int spelled = spelledOut(name, words, at);
            return spelled >= 2 && spelled * 2 > NameWords.of(name).size();
        }).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Whether the word is the name or the top of it, or names one item of the list the name's top is, as "Charge" names
    // an item of charges
    private static boolean namedBy(final String name, final String word) {
        return name.equals(word) || name.startsWith(word + ".") || name.startsWith(word + "[") || isItemOf(name, word);
    }

    private static boolean isItemOf(final String name, final String word) {
        final String top = name.split("[.\\[]", 2)[0];
        return !top.equals(name) && PLURALS.stream()
                .anyMatch(ending -> String.CASE_INSENSITIVE_ORDER.compare(top, word + ending) == 0);
    }

    // How many of the name's words, from its first, the words from this one on spell out
    private static int spelledOut(final String name, final List<String> words, final int at) {
        final List<String> parts = NameWords.of(name);
        int spelled = 0;
        while (spelled < parts.size() && at + spelled < words.size()
                && String.CASE_INSENSITIVE_ORDER.compare(parts.get(spelled), words.get(at + spelled)) == 0) {
            spelled++;
        }
        return spelled;
    }
}
