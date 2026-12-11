package io.github.fiftieshousewife.airgap.localstart.explore.creates;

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
    private static final Pattern SPACE = Pattern.compile("\\s");
    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");

    private FailureText() {
    }

    // The field each sentence of the text is about: of those named, the first its words name, as in "The parameter
    // `fullname` cannot also be provided when `firstname` is populated". A word naming a field that holds others, as
    // `datatables` holds `datatables.data`, names each of those. A single word, such as a part of a message's code or
    // a value of its own, is no sentence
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
            final Matcher word = WORD.matcher(sentence);
            while (SPACE.matcher(sentence.trim()).find() && word.find()) {
                named.addAll(namedBy(word.group(), names));
            }
        }
        return named;
    }

    private static Set<String> firstNamed(final String sentence, final Collection<String> names) {
        final Matcher word = WORD.matcher(sentence);
        while (word.find()) {
            final Set<String> named = namedBy(word.group(), names);
            if (!named.isEmpty()) {
                return named;
            }
        }
        return Collections.emptySet();
    }

    private static Set<String> namedBy(final String word, final Collection<String> names) {
        return names.stream().filter(name -> name.equals(word) || name.startsWith(word + ".")
                || name.startsWith(word + "[")).collect(Collectors.toCollection(LinkedHashSet::new));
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
