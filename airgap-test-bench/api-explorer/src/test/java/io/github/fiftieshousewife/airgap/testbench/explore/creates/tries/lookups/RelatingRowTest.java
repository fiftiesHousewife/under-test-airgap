package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.reference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RelatingRowTest {

    @Test
    @DisplayName("Two ids a join table doesn't relate ask for its row holding both, and neither optional field is left"
            + " out, nor given the row made, after another field asked for a row")
    void asksForTheJoinTablesRowAndKeepsBothFields() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("productId", Field.builder().name("productId").type("integer").required(true).build());
        fields.put("clientId", Field.builder().name("clientId").type("integer").build());
        fields.put("groupId", Field.builder().name("groupId").type("integer").build());
        final CreateTries tries = new CreateTries(fields, ignored -> Optional.empty(),
                LoanCreate.firstBody(LocalDate.of(2026, 12, 17), "POST /loans", fields.values()));
        tries.after(failed(404, "Loan product does not exist", reference("m_product_loan",
                tries.body().get("productId"))));
        final Map<String, String> sent = tries.rowMade("50").getBody();
        final Next next = tries.after(failed(403, "Client is not in Group", relating(sent)));

        assertAll(
                () -> assertThat(next.getNeeded().holdingItsValue().getConditions().getOwn())
                        .containsOnly(Map.entry("client_id", sent.get("clientId")),
                                Map.entry("group_id", sent.get("groupId"))),
                () -> assertThat(tries.rowMade(sent.get("groupId")).getBody()).containsEntry("productId", "50")
                        .containsEntry("clientId", sent.get("clientId")).containsEntry("groupId", sent.get("groupId")));
    }

    private static Lookup relating(final Map<String, String> sent) {
        return Lookup.builder().table("m_group_client").column("group_id").value(sent.get("groupId")).relating(true)
                .conditions(RowConditions.builder().table("m_group_client").lookedUpBy("group_id")
                        .own(Collections.singletonMap("client_id", sent.get("clientId"))).build()).build();
    }
}
