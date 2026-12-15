package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field whose document gives it an email address's or a UUID's format and no example, such as a body that is one
// email address: it is sent a marker written as that format holds it, so a check of the format passes
class TypedMarkerTest {

    @Test
    void sendsAnEmailFieldAndAUuidFieldEachAMarkerOfItsFormat() {
        final Map<String, String> first = new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 12),
                "test").of("POST /reset", Arrays.asList(Field.builder().name("body").type("email").build(),
                Field.builder().name("token").type("uuid").build())).values();

        assertAll(
                () -> assertThat(first.get("body")).matches("[a-z0-9]+@example\\.invalid"),
                () -> assertThat(first.get("token"))
                        .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
    }

    // A field of a format the Java types table holds a plain value for is sent it; one it marks, as a locale, a marker
    @Test
    void sendsAFormatsPlainValueOrAMarkerAsTheJavaTypesTableSays() {
        final Map<String, String> first = new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 12),
                "test").of("POST /prices", Arrays.asList(Field.builder().name("currency").type("currency").build(),
                Field.builder().name("checksum").type("byte").build(),
                Field.builder().name("language").type("locale").build())).values();

        assertAll(
                () -> assertThat(first.get("currency")).isEqualTo("USD"),
                () -> assertThat(first.get("checksum")).isEqualTo("AQID"),
                () -> assertThat(first.get("language")).matches("[a-z0-9]+"));
    }
}
