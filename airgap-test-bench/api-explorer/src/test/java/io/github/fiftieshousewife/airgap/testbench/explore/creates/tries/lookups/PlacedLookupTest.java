package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.failed;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlacedLookupTest {

    private static final String PLACE = "SELECT * FROM m_originator WHERE id = ?#1";

    @Test
    @DisplayName("A lookup at the place a marker showed reads a field leaves another field sending its value as it is")
    void leavesAFieldSendingTheSameIdAsItIs() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        fields.put("order", Field.builder().name("order").type("integer").example("1").build());
        fields.put("originatorId", Field.builder().name("originatorId").type("integer").build());
        final Iterator<String> rows = List.of("1", "3").iterator();
        final CreateTries tries = new CreateTries(fields, ignored -> Optional.of(rows.next()),
                LoanCreate.firstBody(LocalDate.of(2026, 12, 15), "POST /loans", fields.values()));
        final String marker = tries.body().get("originatorId");
        tries.after(failed(404, "Loan Originator with id " + marker + " not found", originator(marker)));
        assertThat(tries.after(failed(404, "Loan Originator with id 1 not found", originator("1"))).getBody())
                .containsEntry("order", "1");
    }

    private static Lookup originator(final String id) {
        return Lookup.builder().table("m_originator").column("id").value(id).referred(true).place(PLACE)
                .conditions(RowConditions.builder().table("m_originator").lookedUpBy("id").build()).build();
    }
}
