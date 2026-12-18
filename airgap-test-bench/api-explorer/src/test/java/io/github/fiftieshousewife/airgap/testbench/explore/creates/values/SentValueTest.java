package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SentValueTest {

    @Test
    @DisplayName("A value swapped for one of the field's allowed values was offered by the rules; one cut keeps "
            + "its source")
    void keepsItsSourceUnlessTheRulesChoseIt() {
        final SentValue allowed = SentValue.of(Fitted.of("A", Fit.ALLOWED_VALUE), ValueSource.MARKER);
        final SentValue cut = SentValue.of(Fitted.of("ag3", Fit.RESHAPED), ValueSource.MARKER);

        assertAll(
                () -> assertThat(allowed.getSource()).isEqualTo(ValueSource.OFFERED),
                () -> assertThat(cut.getSource()).isEqualTo(ValueSource.MARKER),
                () -> assertThat(cut.getFit()).isEqualTo(Fit.RESHAPED));
    }

    @Test
    @DisplayName("A text rewritten in place keeps its value's source, reshaped, and a body's texts keep its order")
    void rewritesTextsKeepingTheirSources() {
        final Map<String, SentValue> body = new LinkedHashMap<>();
        body.put("date", SentValue.of("2026-12-18", ValueSource.RUN_DATE));
        body.put("name", SentValue.of("ag3typ", ValueSource.MARKER));
        final Map<String, String> texts = SentValues.texts(body);
        texts.put("date", "18 December 2026");
        SentValues.rewrite(body, texts);

        assertAll(
                () -> assertThat(SentValues.texts(body)).containsExactly(Map.entry("date", "18 December 2026"),
                        Map.entry("name", "ag3typ")),
                () -> assertThat(body.get("date").getSource()).isEqualTo(ValueSource.RUN_DATE),
                () -> assertThat(body.get("date").getFit()).isEqualTo(Fit.RESHAPED),
                () -> assertThat(body.get("name").getFit()).isEqualTo(Fit.AS_PROPOSED));
    }

    @Test
    @DisplayName("A field's source shows its value's source only where that value was the one sent, and a key's row")
    void showsAValuesSourceOnlyWhereItWasSent() {
        final Map<String, SentValue> held = new LinkedHashMap<>();
        held.put("officeId", SentValue.ofRow(RowOrigin.builder().table("m_office").column("id").key("1").build(),
                ValueSource.ROW));
        held.put("clientId", SentValue.of("7", ValueSource.ROW));
        final Map<String, String> states = new LinkedHashMap<>();
        states.put("officeId", "row");
        states.put("clientId", "fresh row");
        final Map<String, String> sending = new LinkedHashMap<>();
        sending.put("officeId", "1");
        sending.put("clientId", "9");

        final Map<String, FieldSource> shown = FieldSource.of(states, sending, held);

        assertAll(
                () -> assertThat(shown.get("officeId").shown()).isEqualTo(Map.of("state", "row", "source", "row",
                        "fit", "as_proposed", "row", Map.of("table", "m_office", "column", "id", "key", "1"))),
                () -> assertThat(shown.get("clientId").shown()).isEqualTo(Collections.singletonMap("state",
                        "fresh row")));
    }
}
