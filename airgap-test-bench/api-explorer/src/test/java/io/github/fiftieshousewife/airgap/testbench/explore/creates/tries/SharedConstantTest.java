package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Two fields whose example is the same value: each is sent it only where it is one of the values the document lists
// for the field, as a marker can't be one of them; a field that lists none is sent a marker, so the SQL maps it
class SharedConstantTest {

    private static final List<String> ROLES = Arrays.asList("PAYER", "PAYEE");

    @Test
    void sendsASharedExampleToEachFieldThatListsItAndAMarkerToOneThatListsNone() {
        final Map<String, String> first = LoanCreate.firstBody(
                        LocalDate.of(2026, 12, 12),
                        "POST /quotes",
                        Arrays.asList(
                                Field.builder().name("role").type("string").example("PAYER").allowed(ROLES).build(),
                                Field.builder()
                                        .name("initiator")
                                        .type("string")
                                        .example("PAYER")
                                        .allowed(ROLES)
                                        .build(),
                                Field.builder().name("party").type("string").example("PAYER").build()))
                .values();

        assertThat(first).containsEntry("role", "PAYER").containsEntry("initiator", "PAYER")
                .doesNotContainEntry("party", "PAYER");
    }
}
