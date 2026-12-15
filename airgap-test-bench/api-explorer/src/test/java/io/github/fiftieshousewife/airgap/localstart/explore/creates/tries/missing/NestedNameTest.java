package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.missing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A name the code read from a nested object, as a transaction's type reads its scenario, is sent at the one documented
// field whose path ends with it, not at the body's top level; a name a field has, or that two paths end with, stays
class NestedNameTest {

    private static final List<String> FIELDS = List.of("amount", "transactionType.scenario",
            "transactionType.initiator", "debits.amount", "credits.glAccountId", "debits.glAccountId");

    @Test
    void placesEachNameReadAtTheOneDocumentedPathEndingWithIt() {
        assertAll(
                () -> assertThat(DocumentedPaths.of(Map.of("scenario", "string"), FIELDS))
                        .containsExactly(Map.entry("transactionType.scenario", "string")),
                () -> assertThat(DocumentedPaths.of(Map.of("amount", "number"), FIELDS))
                        .containsExactly(Map.entry("amount", "number")),
                () -> assertThat(DocumentedPaths.of(Map.of("glAccountId", "integer"), FIELDS))
                        .containsExactly(Map.entry("glAccountId", "integer")));
    }
}
