package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A field offered a value is offered again only when the code refused the value it holds")
class OfferedAgainTest {

    private static SentBody bodyOf(final Field field) {
        return new SentBody(new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 17), "test")
                .of("POST /products", Collections.singletonList(field)));
    }

    private static SentBody offeredTwice(final List<String> first, final List<String> second) {
        final Field start = Field.builder().name("start").type("integer").build();
        final SentBody sent = bodyOf(start);
        final GivenValues given = new GivenValues(Map.of("start", start), sent);
        offerInANewTry(given, sent, first.toArray(new String[0]));
        offerInANewTry(given, sent, second.toArray(new String[0]));
        return sent;
    }

    private static void offerInANewTry(final GivenValues given, final SentBody sent, final String... values) {
        sent.startTry();
        given.offered("start", new LinkedHashSet<>(Arrays.asList(values)), "the create's rules");
    }

    @Test
    @DisplayName("A field holding an offered value the code's new values leave out is sent the first of them")
    void sendsTheNewValuesFirstWhenTheyLeaveTheHeldOneOut() {
        final SentBody sent = offeredTwice(List.of("90"), List.of("1", "0"));
        assertThat(sent.values()).containsEntry("start", "1");
    }

    @Test
    @DisplayName("A field holding an offered value the code's new values still hold keeps it, and is not changed")
    void keepsTheHeldValueWhenTheNewValuesHoldIt() {
        final SentBody sent = offeredTwice(List.of("90"), List.of("90", "1"));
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
        offerInANewTry(given, sent, "0", "90");
        offerInANewTry(given, sent, "0", "90");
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
