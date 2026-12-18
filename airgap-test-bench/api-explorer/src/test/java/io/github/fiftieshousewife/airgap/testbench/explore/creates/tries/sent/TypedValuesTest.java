package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.sent;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TypedValuesTest {

    @Test
    @DisplayName("A field typed by its Java type is sent a plain value where a marker can't hold the type's form, its "
            + "example where it has one, and a marker where the type takes one")
    void sendsAFieldOfATypeAMarkerCantHoldThePlainValueOfItsTypeAndAnExampleOverIt() {
        final Map<String, String> first = tries(fields(field("currencyCode", "currency", null),
                field("zone", "zone", null), field("every", "duration", "PT2H"),
                field("reference", "uuid", null))).body();

        assertAll(
                () -> assertThat(first).containsEntry("currencyCode", "USD").containsEntry("zone", "UTC")
                        .containsEntry("every", "PT2H"),
                () -> assertThat(UniqueValueMarkers.isMarker(first.get("reference"))).isTrue());
    }
}
