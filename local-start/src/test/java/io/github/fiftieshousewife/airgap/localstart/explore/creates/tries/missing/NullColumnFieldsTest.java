package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.missing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A NOT NULL column a failed INSERT bound a NULL to is written by the field left out whose name has its words, if
// that field alone has them
class NullColumnFieldsTest {

    @Test
    void takesTheOnlyFieldLeftOutWhoseNameHasTheColumnsWords() {
        final Map<String, String> fields = fields("name", "officeId", "note");
        assertAll(
                () -> assertThat(NullColumnFields.of(Set.of("loan.office_id"), fields, Set.of("name")))
                        .containsExactly(Map.entry("officeId", "integer")),
                () -> assertThat(NullColumnFields.of(Set.of("loan.office_id"), fields, Set.of("officeId")))
                        .isEmpty(),
                () -> assertThat(NullColumnFields.of(Set.of("loan.office_id"),
                        fields("officeId", "client.officeId"), Set.of())).isEmpty());
    }

    private static Map<String, String> fields(final String... names) {
        final Map<String, String> fields = new LinkedHashMap<>();
        List.of(names).forEach(name -> fields.put(name, "integer"));
        return fields;
    }
}
