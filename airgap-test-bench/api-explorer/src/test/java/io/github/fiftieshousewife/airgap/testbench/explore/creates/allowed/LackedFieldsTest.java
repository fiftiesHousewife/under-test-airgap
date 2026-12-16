package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LackedFieldsTest {

    @Test
    @DisplayName("A name under a nested value or a list sent was sent; a key of an object sent empty wasn't")
    void takesANameAsSentWhenTheBodySendsANestedValueOrAListsItems() {
        final Map<String, String> sent = Map.of("loan.id", "1", "groupMembers[0]", "2", "config", "{}");
        assertAll(
                () -> assertThat(LackedFields.underSentValue("groupMembers", sent)).isTrue(),
                () -> assertThat(LackedFields.underSentValue("loan.id.value", sent)).isTrue(),
                () -> assertThat(LackedFields.underSentValue("group", sent)).isFalse(),
                () -> assertThat(LackedFields.underSentValue("config.Payload URL", sent)).isFalse());
    }

    @Test
    @DisplayName("A field the code read as null is required by the code, even when a 400 named it too")
    void holdsAFieldTheCodeReadAsRequiredByTheCodeAndOneOnlyA400NamedByItsMessage() {
        final LackedFields lacked = LackedFields.builder()
                .readAsNull(Map.of("officeId", "integer"))
                .named(Map.of("officeId", "integer", "locale", "string"))
                .validated(Map.of())
                .body(Map.of("name", "a3k9"))
                .build();

        assertAll(
                () -> assertThat(lacked.byCode()).containsExactly("officeId"),
                () -> assertThat(lacked.byMessage()).containsExactly("locale"));
    }
}
