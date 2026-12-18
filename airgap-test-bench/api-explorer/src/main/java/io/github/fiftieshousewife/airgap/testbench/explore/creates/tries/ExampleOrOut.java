package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.MissingIds;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.NumberInputs;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.SentValue;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.ValueSource;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a field a failure blames is sent next: its example; if it has none or was sent it once, a plain value of its
// type if it held its marker; else nothing, as it is left out. A field whose value refers to a table's rows keeps a row
// it holds, which a stricter lookup's miss replaces (see ChosenRows), is left out while it holds its marker, as a
// lookup missing it asks for a row, and is otherwise sent its marker again, once: a document's example such as 1 is a
// row's key only by chance, and other fields may send it too, so a lookup by it can't be tied to the field, while a
// lookup missing its marker can. A field the code failed to parse as a number is sent one, whatever type the document
// gives it (see NumberInputs)
final class ExampleOrOut {

    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");

    private ExampleOrOut() {
    }

    // The fields a sentence quoting a marker the body holds is about: the marker is the fault, not the field, as in
    // "`submittedOnDate` is invalid based on the dateFormat: `ag12`", which quotes dateFormat's marker
    static Set<String> aboutQuotedMarkers(final SentBody sent, final String text, final Collection<String> names) {
        final Collection<String> markers = sent.held().unconfirmed().values();
        return SENTENCE.splitAsStream(text).filter(sentence -> markers.stream().anyMatch(sentence::contains))
                .flatMap(sentence -> FailureText.subjects(sentence, names, sent::sends).stream())
                .collect(Collectors.toSet());
    }

    // The fields whose values a failure quotes (see MissingIds), less those sent a number, or left out once they were
    static Set<String> quoted(final SentBody sent, final String text, final String thrown) {
        final Set<String> numbers = NumberInputs.in(thrown, sent.values());
        numbers.stream().filter(field -> !GivenValues.plain(sent, field, NumberInputs.PLAIN))
                .forEach(sent::leaveOut);
        final Set<String> quoted = MissingIds.orQuoted(text, sent.held().unconfirmed(), sent.values());
        quoted.removeAll(numbers);
        return quoted;
    }

    static void of(final SentBody sent, final String field, final String example) {
        final boolean moved = refersToRows(sent, field) ? rowOrMarker(sent, field)
                : example != null && sent.moveTo(field, State.EXAMPLE, SentValue.of(example, ValueSource.EXAMPLE))
                || plainMarker(sent, field);
        if (!moved) {
            sent.leaveOut(field);
        }
    }

    // The field's example, unless its value refers to a table's rows
    static String exampleFor(final SentBody sent, final String field, final String example) {
        return refersToRows(sent, field) ? null : example;
    }

    private static boolean rowOrMarker(final SentBody sent, final String field) {
        return sent.states().isIn(field, State.ROW)
                || !sent.states().isIn(field, State.MARKER) && sent.markerAgain(field);
    }

    private static boolean refersToRows(final SentBody sent, final String field) {
        return sent.firstBody().rules().effectiveRule(field, RuleKind.REFERENCES, sent.values()).isPresent();
    }

    // Whether a field blamed while it held its marker, with no example to send, was sent a plain value of its type
    private static boolean plainMarker(final SentBody sent, final String field) {
        final Optional<String> plain = sent.firstBody().plain(field);
        return sent.states().isIn(field, State.MARKER) && plain.isPresent()
                && GivenValues.plain(sent, field, plain.get());
    }
}
