package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Optional;

// What a field a failure blames is sent next: its example; if it has none or was sent it once, a plain value of its
// type if it held its marker; else nothing, as it is left out
final class ExampleOrOut {

    private ExampleOrOut() {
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
