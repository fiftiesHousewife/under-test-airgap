package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.MissingIds;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.NumberInputs;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a field a failure blames is sent next: its example; if it has none or was sent it once, a plain value of its
// type if it held its marker; else nothing, as it is left out. A field the code failed to parse as a number is sent
// one, whatever type the document gives it (see NumberInputs)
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
        numbers.stream().filter(field -> !sent.moveTo(field, State.PLAIN, NumberInputs.PLAIN))
                .forEach(sent::leaveOut);
        final Set<String> quoted = MissingIds.orQuoted(text, sent.held().unconfirmed(), sent.values());
        quoted.removeAll(numbers);
        return quoted;
    }

    static void of(final SentBody sent, final String field, final String example) {
        if ((example == null || !sent.moveTo(field, State.EXAMPLE, example)) && !plainMarker(sent, field)) {
            sent.leaveOut(field);
        }
    }

    // Whether a field blamed while it held its marker, with no example to send, was sent a plain value of its type
    private static boolean plainMarker(final SentBody sent, final String field) {
        final Optional<String> plain = sent.firstBody().plain(field);
        return sent.states().isIn(field, State.MARKER) && plain.isPresent()
                && sent.moveTo(field, State.PLAIN, plain.get());
    }
}
