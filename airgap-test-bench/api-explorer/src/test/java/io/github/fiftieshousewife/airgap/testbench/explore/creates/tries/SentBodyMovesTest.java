package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.SentValue;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.ValueSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// The value a field moves to in a later try
class SentBodyMovesTest {

    private static SentBody bodyOf(final Field... fields) {
        return new SentBody(LoanCreate.firstBody(LocalDate.of(2026, 12, 12), "POST /loans", Arrays.asList(fields)));
    }

    // A later try's value for a field the document lists constants for: the next constant not yet sent in its place,
    // and no move once every constant was sent
    @Test
    void sendsTheNextConstantInPlaceOfAMarkerAndStopsOnceEachWasSent() {
        final SentBody sent = bodyOf(Field.builder().name("role").type("string")
                .example("PAYER").allowed(Arrays.asList("PAYER", "PAYEE")).build());

        final boolean moved = sent.moveTo("role", SentBody.State.FRESH, SentValue.of("ags157", ValueSource.MARKER));
        final String role = sent.values().get("role");
        final boolean movedAgain = sent.moveTo("role", SentBody.State.PLAIN, SentValue.of("1", ValueSource.PLAIN));

        assertAll(
                () -> assertThat(moved).isTrue(),
                () -> assertThat(role).isEqualTo("PAYEE"),
                () -> assertThat(movedAgain).isFalse());
    }

    // A field whose marker the application rejected, sent a value in its place, then left out: once it turns out
    // needed, it is sent that value again, not the marker
    @Test
    void sendsAFieldLeftOutTheValueThatReplacedItsMarker() {
        final SentBody sent = bodyOf(Field.builder().name("locale").type("string").build());
        sent.moveTo("locale", SentBody.State.PLAIN, SentValue.of("en", ValueSource.PLAIN));
        sent.leaveOut("locale");

        sent.restored("locale");

        assertThat(sent.values()).containsEntry("locale", "en");
    }

    // A plain number the tries choose for a field, when another field holds it, as a list item's order holds the 1 an
    // originator's id would be sent: the next number no field holds, so a lookup by it shows the one field it followed.
    // A number fitted to the field's closed set stays as it is
    @Test
    void sendsAPlainNumberNoOtherFieldHolds() {
        final SentBody sent = bodyOf(Field.builder().name("order").type("integer").build(),
                Field.builder().name("rank").type("integer").build(),
                Field.builder().name("originatorId").type("integer").build());
        GivenValues.plain(sent, "order", "1");
        GivenValues.plain(sent, "rank", "2");

        GivenValues.plain(sent, "originatorId", "1");

        assertAll(() -> assertThat(sent.values()).containsEntry("order", "1"),
                () -> assertThat(sent.values()).containsEntry("originatorId", "3"));
    }

    // Each sent field's source is the state it is in, as the explorer's log of sources writes it
    @Test
    void givesEachFieldsSourceAsTheStateItIsIn() {
        final SentBody sent = bodyOf(Field.builder().name("locale").type("string").example("en").build(),
                Field.builder().name("officeId").type("integer").build());
        GivenValues.plain(sent, "officeId", "1");

        assertThat(sent.states().sources(Arrays.asList("locale", "officeId", "charges[1]"))).containsExactly(
                entry("locale", "example"), entry("officeId", "plain"), entry("charges[1]", "item"));
    }

    @Test
    @DisplayName("An offered value's source says what offered it, until the field moves on another way")
    void givesWhatOfferedAFieldItsValue() {
        final SentBody sent = bodyOf(Field.builder().name("parentId").type("integer").example("1").build(),
                Field.builder().name("type").type("integer").build());
        sent.offer("parentId", "2", "the code's comparisons");
        sent.offer("type", "3", "the code's checks");
        GivenValues.plain(sent, "type", "1");

        assertThat(sent.states().sources(Arrays.asList("parentId", "type"))).containsExactly(
                entry("parentId", "offered by the code's comparisons"), entry("type", "plain"));
    }

    @Test
    @DisplayName("A field referring to a table's rows that a failure blames keeps a row it holds; holding another"
            + " value, it is sent its marker again, never the document's example, and is left out when blamed again")
    void sendsAReferringFieldItsMarkerAgainInPlaceOfTheDocumentsExample() {
        final SentBody sent = referringBody();
        sent.moveTo("productId", SentBody.State.ROW, SentValue.of("2", ValueSource.ROW));
        sent.moveTo("officeId", SentBody.State.PLAIN, SentValue.of("1", ValueSource.PLAIN));

        ExampleOrOut.of(sent, "productId", "1");
        ExampleOrOut.of(sent, "officeId", "1");
        final String blamedOnce = sent.values().get("officeId");
        ExampleOrOut.of(sent, "officeId", "1");

        assertAll(
                () -> assertThat(sent.values()).containsEntry("productId", "2"),
                () -> assertThat(blamedOnce).isNotNull().isNotEqualTo("1"),
                () -> assertThat(sent.values()).doesNotContainKey("officeId"));
    }

    private static SentBody referringBody() {
        final SentBody sent = bodyOf(Field.builder().name("productId").type("integer").example("1").build(),
                Field.builder().name("officeId").type("integer").example("1").build());
        List.of("productId", "officeId").forEach(field -> sent.firstBody().rules().model().add(List.of(Rule.builder()
                .fieldPath(field).keyword("references").values(List.of("m_table.id")).source(RuleSource.BYTECODE)
                .readAt("a.Assembler.assemble").build())));
        return sent;
    }
}
