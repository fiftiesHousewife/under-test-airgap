package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A value an INSERT bound that broke a unique key, as a marker an earlier run sent to a database that kept its row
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
}
