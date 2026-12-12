package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.JoinedRow;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A lookup that found no row, by a value several fields hold, as an example two fields share: the create waits on the
// lookup's table, whose row is then made to meet it, as no one field can be sent another value
class SharedValueLookupTest {

    @Test
    void waitsOnTheTableOfALookupByAValueSeveralFieldsHold() {
        final CreateTries tries = tries(fields(field("bucketId", "integer", "1"),
                field("inMultiplesOf", "integer", "1")));
        tries.after(failed(400, "Validation errors exist."));
        tries.after(failed(400, "The parameter `bucketId` is mandatory."));
        tries.after(failed(400, "The parameter `inMultiplesOf` is mandatory."));
        final Next next = tries.after(failed(500, "Internal Server Error", reference("m_bucket", "1")));

        assertThat(next.getNeeded()).isNotNull().extracting(Lookup::getTable).isEqualTo("m_bucket");
    }

    // A check for an office's holidays by the office's id finds none, as there are none, and the office is there
    @Test
    void asksForNoRowWhenARowHoldsTheKeyAndTheLookupMissedOnlyByItsJoin() {
        final Map<String, Field> fields = fields(field("officeId", "integer", "1"), field("clientId", "integer", "1"));
        final CreateTries tries = new CreateTries(fields, lookup -> lookup.getConditions().getJoined().isEmpty()
                ? Optional.of("1") : Optional.empty(), new FirstBodies(new UniqueValueMarkers(),
                LocalDate.of(2026, 1, 1), "test").of("POST /loans", fields.values()));
        tries.after(failed(400, "Validation errors exist."));
        tries.after(failed(400, "The parameter `officeId` is mandatory."));
        tries.after(failed(400, "The parameter `clientId` is mandatory."));
        final Lookup holidays = Lookup.builder().table("m_office").column("id").value("1").referred(true)
                .conditions(RowConditions.builder().table("m_office").lookedUpBy("id").joined(Collections.singletonList(
                        JoinedRow.builder().column("id").table("m_holiday_office").refersTo("office_id")
                                .conditions(Collections.emptyMap()).build())).build()).build();

        assertThat(tries.after(failed(400, "Validation errors exist.", holidays)).getStep())
                .isNotEqualTo(Next.Step.NEEDS_ROW);
    }
}
