package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MissingIdsTest {

    private static final String MISSING = "Fixed deposit product with identifier 1 does not exist";

    @Test
    void namesTheOneFieldHoldingTheIdThatTheRowsKindNamesWhenSeveralHoldIt() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("productId", "1");
        sent.put("charges[0].feeInterval", "1");
        sent.put("clientId", "2");

        assertAll(
                () -> assertThat(MissingIds.orQuoted(MISSING, Collections.emptyMap(), sent))
                        .containsExactly("productId"),
                () -> assertThat(MissingIds.orQuoted(MISSING, Collections.emptyMap(),
                        Map.of("clientId", "1", "officeId", "1"))).isEmpty(),
                () -> assertThat(MissingIds.orQuoted(MISSING, Collections.emptyMap(), Map.of("officeId", "1")))
                        .containsExactly("officeId"));
    }
}
