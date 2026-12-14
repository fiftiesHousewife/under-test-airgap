package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.reference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.JoinedRow;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A lookup that found no row, by an example several fields send, can't be tied to one of them: the next try sends one
// of them its marker, the others keeping the example, and the SQL then shows whether the lookup followed it
class SharedExampleLookupTest {

    private static final Map<String, Field> FIELDS = fields(field("bucketId", "integer", "1"),
            field("inMultiplesOf", "integer", "1"));

    private static CreateTries examplesBack(final Function<Lookup, Optional<String>> rows) {
        final CreateTries tries = new CreateTries(FIELDS, rows, new FirstBodies(new UniqueValueMarkers(),
                LocalDate.of(2026, 1, 1), "test").of("POST /products", FIELDS.values()));
        tries.after(failed(403, "Fixed Length configuration is only allowed with another strategy."));
        tries.after(failed(403, "Fixed Length configuration is only allowed with another strategy."));
        tries.after(failed(400, "The parameter `bucketId` is mandatory. The parameter `inMultiplesOf` is mandatory."));
        return tries;
    }

    private static long marked(final Next next) {
        return next.getBody().values().stream().filter(value -> !"1".equals(value)).count();
    }

    @Test
    void sendsOneOfTheFieldsSendingTheExampleItsMarker() {
        final CreateTries tries = examplesBack(ignored -> Optional.empty());

        assertThat(marked(tries.after(failed(500, "Internal Server Error", reference("m_bucket", "1"))))).isEqualTo(1);
    }

    @Test
    void sendsTheNextFieldItsMarkerWhenTheLookupStillMissesByTheExample() {
        final CreateTries tries = examplesBack(ignored -> Optional.empty());
        tries.after(failed(500, "Internal Server Error", reference("m_bucket", "1")));
        final Next next = tries.after(failed(500, "Internal Server Error", reference("m_bucket", "1")));

        assertThat(next.getBody().values().stream().filter(value -> !"1".equals(value))
                .collect(Collectors.toList())).hasSize(2);
    }

    // A check for an office's holidays by the office's id finds none, as there are none, and the office is there
    @Test
    void stopsOnTheApplicationsFailureWhenARowHoldsTheKeyAndTheLookupMissedOnlyByItsOtherConditions() {
        final CreateTries tries = examplesBack(lookup -> lookup.getConditions() != null
                && lookup.getConditions().getJoined().isEmpty() ? Optional.of("1") : Optional.empty());
        final Lookup holidays = Lookup.builder().table("m_office").column("id").value("1").referred(true)
                .conditions(RowConditions.builder().table("m_office").lookedUpBy("id").joined(Collections.singletonList(
                        JoinedRow.builder().column("id").table("m_holiday_office").refersTo("office_id")
                                .conditions(Collections.emptyMap()).build())).build()).build();

        final Next next = tries.after(failed(500, "Internal Server Error", holidays));

        assertAll(
                () -> assertThat(next.getStep()).isEqualTo(Next.Step.STOPPED),
                () -> assertThat(next.getText()).isEqualTo("Internal Server Error"));
    }
}
