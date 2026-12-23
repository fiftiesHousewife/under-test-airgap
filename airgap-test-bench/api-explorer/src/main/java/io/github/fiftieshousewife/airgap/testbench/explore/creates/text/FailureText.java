package io.github.fiftieshousewife.airgap.testbench.explore.creates.text;

import io.github.fiftieshousewife.airgap.testbench.openapi.errors.Mentions;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// What a failure's text, its response and the exceptions its request met, points at: the fields whose markers it
// quotes, as a 400 quoting a value it can't read does, and the field each of its sentences is about, as one saying a
// field is missing or not supported does
public final class FailureText {

    private static final Pattern SPACE = Pattern.compile("\\s");
    private static final Pattern DOTTED_CODE = Pattern.compile("\\.?\\b[a-z]+(?:\\.[a-z]+){2,}\\b");
    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");
    private static final Pattern DATE_TIME = Pattern.compile(
            "\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}[:.\\d]*+(?:Z|[+-][:\\d]{4,5})?");

    private FailureText() {
    }

    // The failure the text is, whenever it was met: a framework's default error body holds the time it was sent, so
    // the same error met again differs only there
    public static String withoutTimes(final String text) {
        return text == null ? "" : DATE_TIME.matcher(text).replaceAll("");
    }

    // The field each sentence of the text is about: the first named, as `fullname` in "The parameter `fullname`
    // cannot also be provided when `firstname` is populated". A single word is no sentence (see notTaken too)
    public static Set<String> subjects(final String text, final Collection<String> names) {
        return subjects(text, names, ignored -> true);
    }

    // As above, but not the subject of a sentence that names another field not sent, as "`submittedOnDate` requires a
    // `dateFormat` parameter" is about the field missing, not the one it names first
    public static Set<String> subjects(final String text, final Collection<String> names,
            final Predicate<String> sending) {
        return SENTENCE.splitAsStream(text).flatMap(sentence -> subjectsOf(sentence, names, sending).stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // The names a sentence is about first, if every other name it holds is one of them or is being sent; else none
    private static Set<String> subjectsOf(final String sentence, final Collection<String> names,
            final Predicate<String> sending) {
        final Set<String> first = isSubjectSentence(sentence) ? firstNamed(sentence, names) : Collections.emptySet();
        return named(sentence, names).stream().allMatch(name -> first.contains(name) || sending.test(name)) ? first
                : Collections.emptySet();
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
    // NullPointerException's says 'because "reschedulingType" is null', and don't end it as a JSON response's do. The
    // database's own text is left out (see DatabaseText)
    public static String asProse(final String thrown) {
        return DatabaseText.without(thrown).replace('"', '\'');
    }

    // The field each sentence of the text saying the application doesn't take it is about (see NotTakenFields)
    public static Set<String> notTaken(final String text, final Collection<String> names) {
        return Arrays.stream(SENTENCE.split(text)).filter(Mentions::notTakenIn)
                .flatMap(sentence -> NotTakenFields.in(sentence, names).stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Every field the sentences of the text name, wherever in a sentence, and every field a quoted value of its own
    // holds whole, as a response listing each error with the parameter it is for does
    public static Set<String> named(final String text, final Collection<String> names) {
        final Set<String> named = new LinkedHashSet<>(quotedWhole(text, names));
        for (final String sentence : SENTENCE.split(text)) {
            final SentenceWords words = new SentenceWords(sentence);
            for (int at = 0; words.all().size() > 1 && at < words.all().size(); at++) {
                named.addAll(NamedFields.at(words, at, names));
            }
        }
        return named;
    }

    private static Set<String> quotedWhole(final String text, final Collection<String> names) {
        final Set<String> quoted = quotedValues(text);
        return names.stream()
                .filter(quoted::contains)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // The texts the text quotes, as a JSON response's string values, its keys, a quote followed by a colon, left out
    public static Set<String> quotedValues(final String text) {
        final String[] parts = text.split("\"", -1);
        return IntStream.range(0, parts.length / 2)
                .map(i -> 2 * i + 1)
                .filter(i -> i + 1 >= parts.length || !parts[i + 1].trim().startsWith(":"))
                .mapToObj(i -> parts[i])
                .collect(Collectors.toCollection(HashSet::new));
    }

    public static Set<String> firstNamed(final String sentence, final Collection<String> names) {
        final SentenceWords words = new SentenceWords(sentence);
        for (int at = 0; at < words.all().size(); at++) {
            final Set<String> named = NamedFields.at(words, at, names);
            if (!named.isEmpty()) {
                return named;
            }
        }
        return Collections.emptySet();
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
