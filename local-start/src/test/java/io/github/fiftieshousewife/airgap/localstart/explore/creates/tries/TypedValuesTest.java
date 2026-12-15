package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field typed by its Java type is sent a value of the type: a plain one where a marker can't hold the type's form,
// its example where it has one, and a marker where the type takes one
class TypedValuesTest {

    @Test
    void sendsAFieldOfATypeAMarkerCantHoldThePlainValueOfItsTypeAndAnExampleOverIt() {
        final Map<String, String> first = tries(fields(field("currencyCode", "currency", null),
                field("zone", "zone", null), field("every", "duration", "PT2H"),
                field("reference", "uuid", null))).body();

        assertAll(
                () -> assertThat(first).containsEntry("currencyCode", "USD").containsEntry("zone", "UTC")
                        .containsEntry("every", "PT2H"),
                () -> assertThat(UniqueValueMarkers.isMarker(first.get("reference"))).isTrue());
    }

    private static Field field(final String name, final String type, final String example) {
        return Field.builder().name(name).type(type).example(example).build();
    }

    // A field a failure shows the try lacked, with no example, is given the types table's plain value for its format
    @Test
    void givesALackedFieldOfAFormatTheTypesTablesPlainValueAndAnyOtherNumberOne() {
        assertAll(
                () -> assertThat(FirstBody.plainOfType("currency")).isEqualTo("USD"),
                () -> assertThat(FirstBody.plainOfType("boolean")).isEqualTo("true"),
                () -> assertThat(FirstBody.plainOfType("integer")).isEqualTo("1"));
    }
}
