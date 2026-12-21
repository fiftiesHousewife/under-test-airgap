package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import dk.brics.automaton.Automaton;
import dk.brics.automaton.BasicAutomata;
import dk.brics.automaton.RegExp;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.stream.Stream;

// The shortest text a regular expression matches within a field's lengths, found exactly from the pattern's
// automaton (brics automaton) rather than by trying: the value proposed kept at its start where it can be, the
// pattern matched whole before it is only held somewhere in the text where no anchor forbids that, and the rest
// letters and digits before other printable characters. None where brics can't read the pattern
final class PatternAutomaton {

    static final int LONGEST = 200;

    private static final Automaton LETTERS_AND_DIGITS = BasicAutomata.makeCharRange('a', 'z')
            .union(BasicAutomata.makeCharRange('A', 'Z'))
            .union(BasicAutomata.makeCharRange('0', '9'))
            .repeat();
    private static final Automaton PRINTABLE = BasicAutomata.makeCharRange(' ', '~').repeat();
    private static final List<Automaton> TAILS = Arrays.asList(LETTERS_AND_DIGITS, PRINTABLE);

    private PatternAutomaton() {
    }

    // fittedLength: a length made one the field takes
    static Optional<String> matching(final String pattern, final String proposed, final IntUnaryOperator fittedLength) {
        final Anchors anchors = Anchors.of(pattern);
        final int shortest = fittedLength.applyAsInt(0);
        if (shortest > LONGEST) {
            return Optional.empty();
        }
        final Automaton lengths = BasicAutomata.makeAnyChar()
                .repeat(shortest, Math.min(fittedLength.applyAsInt(LONGEST), LONGEST));
        return BricsSyntax.of(anchors.body)
                .flatMap(PatternAutomaton::automaton)
                .flatMap(whole -> shortestOf(anchors.forms(whole), proposed, lengths));
    }

    private static Optional<Automaton> automaton(final String brics) {
        try {
            return Optional.of(new RegExp(brics, RegExp.NONE).toAutomaton());
        } catch (IllegalArgumentException unreadable) {
            return Optional.empty();
        }
    }

    // Kept before not, whole before somewhere, letters and digits before other characters
    private static Optional<String> shortestOf(final List<Automaton> forms, final String proposed,
            final Automaton lengths) {
        final Automaton kept = BasicAutomata.makeString(proposed);
        return Stream.of(true, false)
                .flatMap(keep -> forms.stream()
                        .flatMap(form -> TAILS.stream()
                                .map(tail -> form.intersection(keep ? kept.concatenate(tail) : tail))))
                .map(candidate -> candidate.intersection(lengths))
                .filter(candidate -> !candidate.isEmpty())
                .map(candidate -> candidate.getShortestExample(true))
                .findFirst();
    }

    // The pattern without the ^ and $ at its ends, and whether each was there
    private static final class Anchors {

        private final String body;
        private final boolean starts;
        private final boolean ends;

        private Anchors(final String body, final boolean starts, final boolean ends) {
            this.body = body;
            this.starts = starts;
            this.ends = ends;
        }

        static Anchors of(final String pattern) {
            final boolean starts = pattern.startsWith("^");
            final boolean ends = pattern.endsWith("$") && !pattern.endsWith("\\$") && pattern.length() > 1;
            return new Anchors(pattern.substring(starts ? 1 : 0, pattern.length() - (ends ? 1 : 0)), starts, ends);
        }

        // The text matched whole, then held somewhere where no anchor forbids it
        List<Automaton> forms(final Automaton whole) {
            final Automaton before = starts ? BasicAutomata.makeEmptyString() : BasicAutomata.makeAnyString();
            final Automaton after = ends ? BasicAutomata.makeEmptyString() : BasicAutomata.makeAnyString();
            return Arrays.asList(whole, before.concatenate(whole).concatenate(after));
        }
    }
}
