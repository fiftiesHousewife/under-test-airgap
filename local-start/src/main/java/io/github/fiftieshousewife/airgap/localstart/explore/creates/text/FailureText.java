package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import io.github.fiftieshousewife.airgap.localstart.openapi.Mentions;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a failure's text, its response and the exceptions its request met, points at: the fields whose markers it
// quotes, as a 400 quoting a value it can't read does, and the field each of its sentences is about, as one saying a
// field is missing or not supported does
public final class FailureText {

    private static final Pattern CAMEL = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])");
    private static final Pattern SPACE = Pattern.compile("\\s");
    private static final Pattern DOTTED_CODE = Pattern.compile("\\.?\\b[a-z]+(?:\\.[a-z]+){2,}\\b");
    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");

    private FailureText() {
    }

    // The field each sentence of the text is about: of those named, the first its words name, as in "The parameter
    // `fullname` cannot also be provided when `firstname` is populated" (see namedAt). A single word, such as a part
    // of a message's code or a value of its own, is no sentence; one saying a field isn't taken is read by notTaken
    public static Set<String> subjects(final String text, final Collection<String> names) {
        return subjects(text, names, ignored -> true);
    }

    // As above, but not the subject of a sentence that names another field not sent, as "`submittedOnDate` requires a
    // `dateFormat` parameter" is about the field missing, not the one it names first
    public static Set<String> subjects(final String text, final Collection<String> names,
            final Predicate<String> sending) {
        final Set<String> subjects = new LinkedHashSet<>();
        for (final String sentence : SENTENCE.split(text)) {
            final Set<String> first = isSubjectSentence(sentence) ? firstNamed(sentence, names)
                    : Collections.emptySet();
            if (named(sentence, names).stream().allMatch(name -> first.contains(name) || sending.test(name))) {
                subjects.addAll(first);
            }
        }
        return subjects;
    }

    // A message code of three or more dotted lowercase words, such as cannot.enable.start.type, as words, joined to
    // the field a code such as msg.product.annualEir.not.allowed holds before it; a field's path, which holds
    // capitals, is kept
    public static String codesAsWords(final String text) {
        final Matcher code = DOTTED_CODE.matcher(text);
        final StringBuffer words = new StringBuffer();
        while (code.find()) {
            code.appendReplacement(words, code.group().replace('.', ' '));
        }
        return code.appendTail(words).toString();
    }

    private static boolean isSubjectSentence(final String sentence) {
        return SPACE.matcher(sentence.trim()).find() && !Mentions.notTakenIn(sentence);
    }

    // An exception's message with its double quotes made single: they hold a name or a value within a sentence, as a
    // NullPointerException's says 'because "reschedulingType" is null', and don't end it as a JSON response's do
    public static String asProse(final String thrown) {
        return thrown.replace('"', '\'');
    }

    // The field each sentence of the text saying the application doesn't take it is about (see NotTakenFields)
    public static Set<String> notTaken(final String text, final Collection<String> names) {
        return Arrays.stream(SENTENCE.split(text)).filter(Mentions::notTakenIn)
                .flatMap(sentence -> NotTakenFields.in(sentence, names).stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Every field the sentences of the text name, wherever in a sentence
    public static Set<String> named(final String text, final Collection<String> names) {
        final Set<String> named = new LinkedHashSet<>();
        for (final String sentence : SENTENCE.split(text)) {
            final SentenceWords words = new SentenceWords(sentence);
            for (int at = 0; words.all().size() > 1 && at < words.all().size(); at++) {
                named.addAll(namedAt(words, at, names));
            }
        }
        return named;
    }

    public static Set<String> firstNamed(final String sentence, final Collection<String> names) {
        final SentenceWords words = new SentenceWords(sentence);
        for (int at = 0; at < words.all().size(); at++) {
            final Set<String> named = namedAt(words, at, names);
            if (!named.isEmpty()) {
                return named;
            }
        }
        return Collections.emptySet();
    }

    // The fields the words from this one on name: by name, as `officeId`; by a name that holds others, as
    // `datatables` holds `datatables.data`; by a nested name's last part, written as a name or quoted; or by the words
    // of a name, as "Office ID"
    // names officeId. If none, the fields whose leading words they spell out, as "Repayments rescheduled date" names
    // repaymentsRescheduledTo
    private static Set<String> namedAt(final SentenceWords words, final int at, final Collection<String> names) {
        final String word = words.all().get(at);
        final Set<String> named = names.stream().filter(name -> namedBy(name, word)
                        || name.endsWith("." + word) && words.namesALastPart(word)
                        || spelledOut(name, words.all(), at) == CAMEL.split(name).length)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return named.isEmpty() ? leadingSpelledOut(words.all(), at, names) : named;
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

    // The fields whose markers, by field, a sentence of the text quotes: a marker that is a whole value of its own, as
    // an error's list of the values it was given holds it, is no sign its field is wrong
    public static Set<String> quoting(final String text, final Map<String, String> markers) {
        final List<String> sentences = Arrays.asList(SENTENCE.split(text));
        return markers.entrySet().stream().filter(marker -> sentences.stream().anyMatch(sentence ->
                sentence.contains(marker.getValue()) && !sentence.trim().equals(marker.getValue())))
                .map(Map.Entry::getKey).collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
