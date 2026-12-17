package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A field offered a value is offered again only when the code refused the value it holds")
class OfferedAgainTest {

    private static SentBody bodyOf(final Field field) {
        return new SentBody(
                LoanCreate.firstBody(LocalDate.of(2026, 12, 17), "POST /products", Collections.singletonList(field)));
    }

    private static SentBody offeredTwice(final String first, final String second) {
        final Field start = Field.builder().name("start").type("integer").build();
        final SentBody sent = bodyOf(start);
        final GivenValues given = new GivenValues(Map.of("start", start), sent);
        offerInANewTry(given, sent, first);
        offerInANewTry(given, sent, second);
        return sent;
    }

    private static void offerInANewTry(final GivenValues given, final SentBody sent, final String value) {
        sent.startTry();
        given.offered("start", value, "the create's rules");
    }

    @Test
    @DisplayName("A field holding an offered value is sent a new one offered")
    void sendsTheNewValueOffered() {
        final SentBody sent = offeredTwice("90", "1");
        assertThat(sent.values()).containsEntry("start", "1");
    }

    @Test
    @DisplayName("A field holding an offered value that is offered again keeps it, and is not changed")
    void keepsTheHeldValueWhenItIsOfferedAgain() {
        final SentBody sent = offeredTwice("90", "90");
        assertAll(
                () -> assertThat(sent.values()).containsEntry("start", "90"),
                () -> assertThat(sent.changed()).isEmpty());
    }

    @Test
    @DisplayName("An offer its field's limits fit back to the value it holds is no change, so the body isn't resent")
    void makesNoChangeWhenTheLimitsFitTheOfferToTheHeldValue() {
        final Field start = Field.builder().name("start").type("integer")
                .limits(Map.of("minimum", "1", "maximum", "12")).build();
        final SentBody sent = bodyOf(start);
        final GivenValues given = new GivenValues(Map.of("start", start), sent);
        offerInANewTry(given, sent, "0");
        offerInANewTry(given, sent, "0");
        assertAll(
                () -> assertThat(sent.values()).containsEntry("start", "1"),
                () -> assertThat(sent.changed()).isEmpty());
    }

    @Test
    @DisplayName("Only an offer that fits to the value held is no move: another state, or another value, is one")
    void treatsOnlyAnOfferOfTheHeldValueAsNoMove() {
        assertAll(
                () -> assertThat(FieldStates.offersTheHeld(SentBody.State.OFFERED, Optional.of("1"), "1")).isTrue(),
                () -> assertThat(FieldStates.offersTheHeld(SentBody.State.PLAIN, Optional.of("1"), "1")).isFalse(),
                () -> assertThat(FieldStates.offersTheHeld(SentBody.State.OFFERED, Optional.of("2"), "1")).isFalse(),
                () -> assertThat(FieldStates.offersTheHeld(SentBody.State.OFFERED, Optional.empty(), null))
                        .isFalse());
    }
}
