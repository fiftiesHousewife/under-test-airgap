package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// Test classes are grouped by each path after the leading parts every path shares, then after a leading api, rest or
// version part; paths that share nothing are kept whole, and one never loses its last part
class GroupingPathsTest {

    @Test
    void groupsAfterTheSharedPartsAndTheApiAndVersionParts() {
        final GroupingPaths ledger = GroupingPaths.of(Arrays.asList("/ledger-service/actuator/health",
                "/ledger-service/api/v1/clients/{clientId}", "/ledger-service/api/v1/loans?command=approve", "/login"));
        final GroupingPaths petclinic = GroupingPaths.of(Arrays.asList("/owners/new", "/owners/{ownerId}",
                "/vets.html"));
        assertAll(
                () -> assertThat(ledger.of("/ledger-service/api/v1/clients/{clientId}"))
                        .isEqualTo("/clients/{clientId}"),
                () -> assertThat(ledger.of("/ledger-service/actuator/health")).isEqualTo("/actuator/health"),
                () -> assertThat(petclinic.of("/owners/{ownerId}")).isEqualTo("/owners/{ownerId}"),
                () -> assertThat(GroupingPaths.of(Arrays.asList("/api/v1", "/api/v1")).of("/api/v1"))
                        .isEqualTo("/v1"),
                () -> assertThat(GroupingPaths.of(Arrays.asList("/", "/shop/owners/new", "/shop/vets"))
                        .of("/shop/vets")).as("the root listed first").isEqualTo("/vets"));
    }
}
