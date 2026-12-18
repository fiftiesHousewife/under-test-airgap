package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fitted;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A value chosen for a field is used up only once the body holds it")
class BodyValuesTest {

    private static BodyValues kinds() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(Rule.builder()
                .fieldPath("kind")
                .keyword("enum")
                .values(List.of("FIXED", "FLOAT"))
                .source(RuleSource.BYTECODE)
                .readAt("a.Loans.create")
                .build()));
        return BodyValues.of(Map.of("kind", "string"), model);
    }

    @Test
    @DisplayName("A value chosen but not sent is chosen again; one sent isn't, and the body holds it")
    void usesUpAValueOnlyOnceSent() {
        final BodyValues values = kinds();
        final Map<String, String> body = new HashMap<>();
        final String first = values.toSend("kind", "x", body).map(Fitted::getText).orElseThrow();
        final String again = values.toSend("kind", "x", body).map(Fitted::getText).orElseThrow();
        values.sent("kind", first);
        body.put("kind", first);

        assertAll(
                () -> assertThat(again).isEqualTo(first),
                () -> assertThat(body).containsEntry("kind", first),
                () -> assertThat(values.toSend("kind", "x", body).map(Fitted::getText)).contains("FLOAT"));
    }
}
