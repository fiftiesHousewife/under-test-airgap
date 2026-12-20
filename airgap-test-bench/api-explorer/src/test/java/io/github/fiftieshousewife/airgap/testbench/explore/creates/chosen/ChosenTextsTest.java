package io.github.fiftieshousewife.airgap.testbench.explore.creates.chosen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChosenTextsTest {

    @Test
    @DisplayName("A body's texts by path become JSON for the core and come back as the same texts")
    void keepsEachValueThroughTheJsonTheCoreChoosesFrom() {
        final Map<String, String> texts = new LinkedHashMap<>();
        texts.put("clientId", "7");
        texts.put("principal", "1500.50");
        texts.put("submittedOnDate", "04 March 2009");
        texts.put("charges[0].amount", "12");
        texts.put("address.city", "Leeds");
        texts.put("active", "true");
        assertThat(ChosenTexts.texts(ChosenTexts.nested(texts))).isEqualTo(texts);
    }
}
