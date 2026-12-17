package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.failed;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SharedKeyRowTest {

    @Test
    @DisplayName("A field whose lookup only rows with a key another field sends meet is sent one, not left out")
    void sendsARowWhoseKeyAnotherFieldSendsWhereNoOtherRowMeetsTheLookup() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("frequency", Field.builder().name("frequency").type("integer").example("2").build());
        fields.put("charges.chargeId", Field.builder().name("charges.chargeId").type("integer").build());
        fields.put("charges.amount", Field.builder().name("charges.amount").type("number").example("100").build());
        final CreateTries tries = new CreateTries(
                fields,
                lookup -> lookup.getConditions().getAvoided().contains("2") ? Optional.empty() : Optional.of("2"),
                LoanCreate.firstBody(LocalDate.of(2026, 12, 17), "POST /deposits", fields.values()));
        final String marker = tries.body().get("charges.chargeId");

        assertThat(tries.after(failed(404, "Charge with identifier " + marker + " does not exist", Lookup.builder()
                .table("m_charge").column("id").value(marker).referred(true).conditions(RowConditions.builder()
                        .table("m_charge").lookedUpBy("id").build()).build())).getBody())
                .containsEntry("charges.chargeId", "2").containsEntry("frequency", "2");
    }
}
