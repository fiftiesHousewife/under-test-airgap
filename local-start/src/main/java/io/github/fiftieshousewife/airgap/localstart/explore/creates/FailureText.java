package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a failure's text, its response and the exceptions its request met, points at: the fields whose markers it
// quotes, as a 400 quoting a value it can't read does, and the field each of its sentences is about, as one saying a
// field is missing or not supported does
final class FailureText {

    private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern CAMEL = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])");
    private static final Pattern SPACE = Pattern.compile("\\s");
    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");

    private FailureText() {
    }

    // The field each sentence of the text is about: of those named, the first its words name, as in "The parameter
    // `fullname` cannot also be provided when `firstname` is populated" (see namedAt). A single word, such as a part
    // of a message's code or a value of its own, is no sentence
    static Set<String> subjects(final String text, final Collection<String> names) {
        final Set<String> subjects = new LinkedHashSet<>();
        for (final String sentence : SENTENCE.split(text)) {
            if (SPACE.matcher(sentence.trim()).find()) {
                subjects.addAll(firstNamed(sentence, names));
            }
        }
        return subjects;
    }

    // Every field the sentences of the text name, wherever in a sentence
    static Set<String> named(final String text, final Collection<String> names) {
        final Set<String> named = new LinkedHashSet<>();
        for (final String sentence : SENTENCE.split(text)) {
            final List<String> words = wordsOf(sentence);
            for (int at = 0; words.size() > 1 && at < words.size(); at++) {
                named.addAll(namedAt(words, at, names));
            }
        }
        return named;
    }

    private static Set<String> firstNamed(final String sentence, final Collection<String> names) {
        final List<String> words = wordsOf(sentence);
        for (int at = 0; at < words.size(); at++) {
            final Set<String> named = namedAt(words, at, names);
            if (!named.isEmpty()) {
                return named;
            }
        }
        return Collections.emptySet();
    }

    private static List<String> wordsOf(final String sentence) {
        final List<String> words = new ArrayList<>();
        final Matcher word = WORD.matcher(sentence);
        while (word.find()) {
            words.add(word.group());
        }
        return words;
    }

    // The fields the words from this one on name: by name, as `officeId`; by a name that holds others, as
    // `datatables` holds `datatables.data`; by a nested name's last part; or by the words of a name, as "Office ID"
    // names officeId
    private static Set<String> namedAt(final List<String> words, final int at, final Collection<String> names) {
        final String word = words.get(at);
        return names.stream().filter(name -> namedBy(name, word) || spelledOut(name, words, at))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Whether the word is the name, the top of it, or the last part of a nested name, as `fromDate` names
    // ratePeriods.fromDate
    private static boolean namedBy(final String name, final String word) {
        return name.equals(word) || name.startsWith(word + ".") || name.startsWith(word + "[")
                || name.endsWith("." + word);
    }

    private static boolean spelledOut(final String name, final List<String> words, final int at) {
        final String[] parts = CAMEL.split(name);
        boolean all = at + parts.length <= words.size();
        for (int part = 0; all && part < parts.length; part++) {
            all = String.CASE_INSENSITIVE_ORDER.compare(parts[part], words.get(at + part)) == 0;
        }
        return all;
    }

    // The fields whose markers, by field, a sentence of the text quotes: a marker that is a whole value of its own, as
    // an error's list of the values it was given holds it, is no sign its field is wrong
    static Set<String> quoting(final String text, final Map<String, String> markers) {
        final List<String> sentences = Arrays.asList(SENTENCE.split(text));
        return markers.entrySet().stream().filter(marker -> sentences.stream().anyMatch(sentence ->
                sentence.contains(marker.getValue()) && !sentence.trim().equals(marker.getValue())))
                .map(Map.Entry::getKey).collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
