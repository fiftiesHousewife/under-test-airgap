package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A first body's marker is written as the field's format holds it and meets the rules held before the try")
class TypedMarkerTest {

    @Test
    void sendsAnEmailFieldAndAUuidFieldEachAMarkerOfItsFormat() {
        final Map<String, String> first = LoanCreate.firstBody(
                        LocalDate.of(2026, 12, 12),
                        "POST /reset",
                        Arrays.asList(
                                Field.builder().name("body").type("email").build(),
                                Field.builder().name("token").type("uuid").build()))
                .values();

        assertAll(
                () -> assertThat(first.get("body")).matches("[a-z0-9]+@example\\.invalid"),
                () -> assertThat(first.get("token"))
                        .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
    }

    // A field of a format the Java types table holds a plain value for is sent it; one it marks, as a locale, a marker
    @Test
    void sendsAFormatsPlainValueOrAMarkerAsTheJavaTypesTableSays() {
        final Map<String, String> first = LoanCreate.firstBody(
                        LocalDate.of(2026, 12, 12),
                        "POST /prices",
                        Arrays.asList(
                                Field.builder().name("currency").type("currency").build(),
                                Field.builder().name("checksum").type("byte").build(),
                                Field.builder().name("language").type("locale").build()))
                .values();

        assertAll(
                () -> assertThat(first.get("currency")).isEqualTo("USD"),
                () -> assertThat(first.get("checksum")).isEqualTo("AQID"),
                () -> assertThat(first.get("language")).matches("[a-z0-9]+"));
    }

    @Test
    @DisplayName("A bound the code holds shapes the first value, before any try fails")
    void meetsABoundTheCodeHolds() {
        final List<Field> fields = List.of(Field.builder().name("term").type("integer").build());
        final CreateRequestRules model = LoanCreate.documentRules(fields);
        model.add(List.of(Rule.builder()
                .fieldPath("term")
                .keyword("maximum")
                .values(List.of("12"))
                .source(RuleSource.BYTECODE)
                .readAt("a.TermValidator.check")
                .build()));

        final FirstBodies firsts = new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 3, 9), "test");
        assertThat(firsts.of("POST /loans", fields, model).values())
                .hasEntrySatisfying("term", value -> assertThat(Long.parseLong(value)).isBetween(0L, 12L));
    }

    @Test
    @DisplayName("A field whose marker breaks its pattern is sent its example")
    void sendsTheExampleWhereTheMarkerBreaksAPattern() {
        final List<Field> fields = List.of(Field.builder()
                .name("code")
                .type("string")
                .example("ABC")
                .limits(Map.of("pattern", "^[A-Z]+$"))
                .build());

        assertThat(LoanCreate.firstBody(LocalDate.of(2026, 3, 9), "POST /codes", fields).values())
                .containsEntry("code", "ABC");
    }
}
