package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Each form an error writes a field's path in, read as the explorer keys the field
class FieldPathsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "items[0].price | items[0].price",
        "Order[\"items\"]->java.util.ArrayList[0]->Item[\"price\"] | items[0].price",
        "Order[\\\"rule\\\"]->Order$Rule[\\\"frequency\\\"] | rule.frequency",
        "$.items[0].price | items[0].price",
        "#/items/0/price | items[0].price",
        "/profile/color | profile.color",
        "/0/price | [0].price",
        "$[0].price | [0].price",
        "/rates/a~1b | rates.a/b"})
    void readsEachFormAsTheExplorersKey(final String written, final String key) {
        assertThat(FieldPaths.of(written)).isEqualTo(key);
    }

    @Test
    void findsTheFieldSentByItsKeyOrTheOnlyOneWhosePathEndsInIt() {
        final List<String> sent = List.of("officeId", "rule.frequency", "client.id", "office.id", "items.price",
                "items[1].price", "members[0]");
        assertAll(
                () -> assertThat(FieldPaths.in("officeId", sent)).hasValue("officeId"),
                () -> assertThat(FieldPaths.in("$.frequency", sent)).hasValue("rule.frequency"),
                () -> assertThat(FieldPaths.in("id", sent)).isEmpty(),
                () -> assertThat(FieldPaths.in("name", sent)).isEmpty(),
                () -> assertThat(FieldPaths.in("Order[\"items\"]->ArrayList[0]->Item[\"price\"]", sent))
                        .hasValue("items.price"),
                () -> assertThat(FieldPaths.in("$.items[1].price", sent)).hasValue("items[1].price"),
                () -> assertThat(FieldPaths.in("Group[\"members\"]->HashSet[0]", sent)).hasValue("members[0]"),
                () -> assertThat(FieldPaths.in("Order[\"rule\"]->Rule[\"officeId\"]", sent)).hasValue("officeId"),
                () -> assertThat(FieldPaths.in("order.officeId[1]", sent)).hasValue("officeId"));
    }

    // Bean Validation's path for a method's parameter starts with the method's and the parameter's names
    @Test
    void findsTheLongestKeyAPathWithStepsBeforeItEndsIn() {
        assertThat(FieldPaths.in("createAppointments.appointments.appointmentDefaults.startTime",
                List.of("appointments.startTime", "appointmentDefaults.startTime", "startTime")))
                .hasValue("appointmentDefaults.startTime");
    }

    @Test
    void givesAPathsLastNameWithoutItsIndexes() {
        assertAll(
                () -> assertThat(FieldPaths.lastName("items[0].price")).isEqualTo("price"),
                () -> assertThat(FieldPaths.lastName("order.tags[1]")).isEqualTo("tags"),
                () -> assertThat(FieldPaths.lastName("rank")).isEqualTo("rank"));
    }
}
