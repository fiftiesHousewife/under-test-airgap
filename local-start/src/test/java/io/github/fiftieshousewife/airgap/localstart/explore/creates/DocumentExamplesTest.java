package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DocumentExamplesTest {

    @Test
    void givesAFieldTheExampleTheDocumentGivesMostOftenToAFieldOfItsNameElsewhere() {
        final Map<String, String> rates = new HashMap<>();
        rates.put("locale", null);
        rates.put("ratePeriods.fromDate", "");
        final DocumentExamples examples = new DocumentExamples(Arrays.asList(rates,
                Collections.singletonMap("locale", "en"), Collections.singletonMap("locale", "en"),
                Collections.singletonMap("locale", "fr"), Collections.singletonMap("fromDate", "01 July 2026")));

        assertAll(
                () -> assertThat(examples.of("locale")).hasValue("en"),
                () -> assertThat(examples.of("ratePeriods.fromDate")).hasValue("01 July 2026"),
                () -> assertThat(examples.of("currencyCode")).isEmpty());
    }
}
