package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A behaviour that sent a template's text, in its address once decoded, its form's values or its body, gets no test;
// nor does one that left a part of its path in braces with no value
class UnrenderedTest {

    private static Map<String, Object> sent(final String address, final Object values, final String body) {
        final Map<String, Object> behaviour = new HashMap<>();
        behaviour.put("address", address);
        behaviour.put("values", values);
        behaviour.put("body", body);
        return behaviour;
    }

    @Test
    void findsATemplatesTextWhereverTheBehaviourSentIt() {
        assertAll(
                () -> assertThat(Unrendered.holdsTemplateText(sent("/vets.html?page=__%24%7Bi%7D__", null, null)))
                        .isTrue(),
                () -> assertThat(Unrendered.holdsTemplateText(sent("/", Collections.singletonMap("id", "*{id}"),
                        null))).isTrue(),
                () -> assertThat(Unrendered.holdsTemplateText(sent("/api/hooks", null, "{\"name\":\"#{name}\"}")))
                        .isTrue(),
                () -> assertThat(Unrendered.holdsTemplateText(sent("/", null, "petId=%24%7Bpet.id%7D"))).isTrue(),
                () -> assertThat(Unrendered.holdsTemplateText(sent("/owners?lastName=%7Bx", Collections.singletonMap(
                        "city", "airgap"), "{\"amount\":100}"))).isFalse(),
                () -> assertThat(Unrendered.holdsTemplateText(sent("/bad%zz", null, null))).isFalse());
    }

    private static Map<String, Object> ended(final String address, final Map<String, String> values,
            final String endedAt) {
        final Map<String, Object> behaviour = sent(address, values, null);
        behaviour.put("ended_at", endedAt);
        behaviour.put("given", Collections.singletonList("officeId"));
        return behaviour;
    }

    @Test
    void findsAPathPartLeftInBraces() {
        final Map<String, String> filled = Collections.singletonMap("clientId", "7");
        assertAll(
                () -> assertThat(Unrendered.holdsUnfilledPath(ended("/api/clients/{clientId}",
                        Collections.emptyMap(), "/api/clients/7"))).isTrue(),
                () -> assertThat(Unrendered.holdsUnfilledPath(ended("/api/clients/{clientId}", filled,
                        "/api/clients/%7BclientId%7D"))).isTrue(),
                () -> assertThat(Unrendered.holdsUnfilledPath(ended("/api/clients/{clientId}", filled,
                        "/api/clients/7?q=%7Bx%7D"))).isFalse(),
                () -> assertThat(Unrendered.holdsUnfilledPath(ended("/api/offices/{officeId}",
                        Collections.emptyMap(), "/api/offices/1"))).isFalse());
    }
}
