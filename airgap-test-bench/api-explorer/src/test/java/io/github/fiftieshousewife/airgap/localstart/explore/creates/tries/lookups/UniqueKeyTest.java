package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A value already held where it must be unique, as a marker or an example an earlier run sent to a database that kept
// its row
class UniqueKeyTest {

    @Test
    void sendsAFieldWhoseValueBrokeAUniqueKeyANewMarker() {
        final CreateTries tries = tries(fields());
        final String clashed = tries.body().get("externalId");
        final Map<String, String> next = tries.after(TryOutcome.builder().status(403)
                .text("The request caused a data integrity issue to be fired by the database.").clash(clashed).build())
                .getBody();

        assertAll(
                () -> assertThat(next.get("externalId")).isNotEqualTo(clashed),
                () -> assertThat(UniqueValueMarkers.isMarker(next.get("externalId"))).isTrue());
    }

    @Test
    void sendsAFieldWhoseExampleBrokeAUniqueKeyAMarker() {
        final CreateTries tries = tries(fields());

        assertThat(UniqueValueMarkers.isMarker(tries.after(TryOutcome.builder().status(403).text("")
                .clash("en_GB").build()).getBody().get("locale"))).isTrue();
    }

    @Test
    void sendsAFieldWhoseExampleAFailureSaidExistsANewMarkerOnceItIsMandatory() {
        final CreateTries tries = tries(fields(field("accountNo", "string", "EXT-001")));
        tries.after(TryOutcome.builder().status(403).text("Loan with account no 'EXT-001' already exists").build());

        assertThat(UniqueValueMarkers.isMarker(tries.after(TryOutcome.builder().status(400)
                .text("The parameter `accountNo` is mandatory.").build()).getBody().get("accountNo"))).isTrue();
    }

    @Test
    void sendsAFieldWhoseMarkerWasOutOfItsColumnsRangeAPlainNumber() {
        final CreateTries tries = tries(fields(field("feeInterval", "integer", null)));
        final String marker = tries.body().get("feeInterval");

        assertThat(tries.after(TryOutcome.builder().status(403).text("").overflow(marker).build()).getBody())
                .containsEntry("feeInterval", "1");
    }

    @Test
    void sendsAListItemsFieldWhoseMarkerWasTooLongForItsNumberColumnAPlainNumber() {
        final CreateTries tries = tries(fields(field("criteriaName", "string", "High risk"),
                field("definitions[0].provisioningPercentage", "number", null)));
        final String marker = tries.body().get("definitions[0].provisioningPercentage");

        assertThat(tries.after(TryOutcome.builder().status(403)
                .text("The request caused a data integrity issue to be fired by the database.").overflow(marker)
                .build()).getBody()).containsEntry("definitions[0].provisioningPercentage", "1");
    }
}
