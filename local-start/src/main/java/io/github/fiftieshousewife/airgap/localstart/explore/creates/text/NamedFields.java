package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The fields a sentence's words name from one word on (see FailureText): by name, by a nested name's last part, or
// by the words a name is made of
final class NamedFields {

    private static final Pattern CAMEL = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])");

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
                || spelledOut(name, words.all(), at) == CAMEL.split(name).length;
    }

    // The fields whose leading words, two at least and more than half of them, the words from this one on spell out
    private static Set<String> leadingSpelledOut(final List<String> words, final int at,
            final Collection<String> names) {
        return names.stream().filter(name -> {
            final int spelled = spelledOut(name, words, at);
            return spelled >= 2 && spelled * 2 > CAMEL.split(name).length;
        }).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Whether the word is the name or the top of it
    private static boolean namedBy(final String name, final String word) {
        return name.equals(word) || name.startsWith(word + ".") || name.startsWith(word + "[");
    }

    // How many of the name's words, from its first, the words from this one on spell out
    private static int spelledOut(final String name, final List<String> words, final int at) {
        final String[] parts = CAMEL.split(name);
        int spelled = 0;
        while (spelled < parts.length && at + spelled < words.size()
                && String.CASE_INSENSITIVE_ORDER.compare(parts[spelled], words.get(at + spelled)) == 0) {
            spelled++;
        }
        return spelled;
    }
}
