package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EqualFirstBodyTest {

    @Test
    @DisplayName("A first try sends a field held equal to another, listed before it, the other field's value")
    void sendsAFieldHeldEqualToAnotherTheOthersValue() {
        final List<Field> fields = List.of(
                Field.builder().name("repeatPassword").type("string").build(),
                Field.builder().name("password").type("string").build());
        final CreateRequestRules model = LoanCreate.documentRules(fields);
        model.add(List.of(Rule.builder()
                .fieldPath("repeatPassword")
                .keyword("sameAs")
                .value("password")
                .source(RuleSource.BYTECODE)
                .readAt("a.Users.changePassword")
                .build()));

        final Map<String, String> first = new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 17), "test")
                .of("POST /pwd", fields, model)
                .values();

        assertThat(first.get("repeatPassword")).isEqualTo(first.get("password"));
    }
}
