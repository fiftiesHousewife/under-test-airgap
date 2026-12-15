package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A field given a row's id is given a row whose id no other field sends, so a later lookup by that id shows the one
// field it followed: the originators' first row holds 1, which the order sends too, and their second holds 2
class AvoidedRowTest {

    @Test
    void sendsTheIdOfARowNoOtherFieldSends() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("order", Field.builder().name("order").type("integer").example("1").build());
        fields.put("originatorId", Field.builder().name("originatorId").type("integer").build());
        final CreateTries tries = new CreateTries(fields, lookup -> Optional.of(lookup.getConditions().getAvoided()
                .contains("1") ? "2" : "1"), new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 15),
                "test").of("POST /loans", fields.values()));
        final String marker = tries.body().get("originatorId");

        assertThat(tries.after(failed(404, "Loan Originator with id " + marker + " not found", Lookup.builder()
                .table("m_originator").column("id").value(marker).referred(true).conditions(RowConditions.builder()
                        .table("m_originator").lookedUpBy("id").build()).build())).getBody())
                .containsEntry("originatorId", "2").containsEntry("order", "1");
    }
}
