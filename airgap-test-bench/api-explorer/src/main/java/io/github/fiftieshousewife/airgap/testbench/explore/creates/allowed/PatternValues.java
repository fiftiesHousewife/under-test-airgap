package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

// A text a regular expression matches: the shortest its automaton holds (see PatternAutomaton), checked with Java's own
// matcher, as brics reads a few forms otherwise. Where brics can't read the pattern, as for a lookahead, found by
// trying: the value proposed; the value followed by a filler, at each
// length at least the value's, so the value stays whole and its marker traces it; the value cut to each shorter
// length, made a marker once chosen (see UniqueValueMarkers); then each filler alone. The value kept whole comes
// first, then the rest, and in each a whole match before one that only holds the pattern somewhere. A filler cycles
// through letters, digits and signs with no character next to itself; the lengths are each the pattern counts, as
// {12,50}, and a few common ones. A password's rules, a capital, a digit and a sign with no character repeated, are
// met by the most varied filler. A pattern none of them matches gives none
final class PatternValues {

    private static final Pattern COUNT = Pattern.compile("\\{(\\d{1,3})(?:,(\\d{1,3}))?}");
    private static final List<String> FILLERS = Arrays.asList("abcdefghijklmnopqrstuvwxyz", "0123456789",
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "Aa0Bb1Cc2Dd3Ee4Ff5Gg6Hh7Ii8Jj9", "Aa0!Bb1@Cc2#Dd3$Ee4%Ff5^Gg6&Hh7*Ii8-Jj9+");

    private PatternValues() {
    }

    static Optional<String> of(final String pattern, final String proposed, final IntUnaryOperator fittedLength) {
        final Pattern compiled;
        try {
            compiled = Pattern.compile(pattern);
        } catch (PatternSyntaxException unreadable) {
            return Optional.empty();
        }
        final Optional<String> exact = PatternAutomaton.matching(pattern, proposed, fittedLength)
                .filter(text -> compiled.matcher(text).find());
        if (exact.isPresent()) {
            return exact.map(text -> marked(text, proposed, compiled));
        }
        final List<String> tried = candidates(proposed, lengths(pattern, fittedLength).boxed()
                .collect(Collectors.toList()));
        final Optional<String> kept = matching(tried.stream().filter(text -> text.startsWith(proposed)), compiled);
        return (kept.isPresent() ? kept : matching(tried.stream(), compiled))
                .map(text -> marked(text, proposed, compiled));
    }

    // The first text the pattern matches whole, else the first that holds it somewhere
    private static Optional<String> matching(final Stream<String> texts, final Pattern compiled) {
        final List<String> each = texts.collect(Collectors.toList());
        final Optional<String> whole = each.stream().filter(text -> compiled.matcher(text).matches()).findFirst();
        return whole.isPresent() ? whole : each.stream().filter(text -> compiled.matcher(text).find()).findFirst();
    }

    private static List<String> candidates(final String proposed, final List<Integer> lengths) {
        return Stream.of(Stream.of(proposed),
                        lengths.stream().filter(length -> length >= proposed.length())
                                .flatMap(length -> FILLERS.stream().map(filler -> repeated(proposed + filler, length))),
                        lengths.stream().filter(length -> length < proposed.length())
                                .map(length -> proposed.substring(0, length)),
                        lengths.stream().flatMap(length -> FILLERS.stream().map(filler -> repeated(filler, length))))
                .flatMap(Function.identity())
                .filter(text -> !text.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    // A value cut short as a marker cut is, so the mapping still links it, where that cut matches too; only the cut
    // chosen is made one
    private static String marked(final String text, final String proposed, final Pattern compiled) {
        if (text.length() >= proposed.length() || !proposed.startsWith(text)) {
            return text;
        }
        final String cut = UniqueValueMarkers.cut(proposed, text.length());
        return compiled.matcher(cut).find() ? cut : text;
    }

    // The lengths to try, shortest first: each the pattern counts, and a few common ones, kept within the field's
    private static IntStream lengths(final String pattern, final IntUnaryOperator fittedLength) {
        final TreeSet<Integer> lengths = new TreeSet<>(Arrays.asList(1, 4, 8, 12, 16, 24, 32));
        final Matcher count = COUNT.matcher(pattern);
        while (count.find()) {
            lengths.add(Integer.parseInt(count.group(1)));
            Optional.ofNullable(count.group(2)).filter(most -> !most.isEmpty()).map(Integer::parseInt)
                    .ifPresent(lengths::add);
        }
        return lengths.stream()
                .mapToInt(Integer::intValue)
                .map(fittedLength)
                .filter(length -> length <= PatternAutomaton.LONGEST)
                .distinct();
    }

    private static String repeated(final String text, final int length) {
        final StringBuilder longer = new StringBuilder(text);
        while (longer.length() < length) {
            longer.append(text);
        }
        return longer.substring(0, length);
    }
}
