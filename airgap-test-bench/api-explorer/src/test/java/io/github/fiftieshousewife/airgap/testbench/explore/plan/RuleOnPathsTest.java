package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RuleOnPathsTest {

    private static final Rule REPEATED = Rule.builder()
            .fieldPath("repeatPassword")
            .keyword("sameAs")
            .value("password")
            .source(RuleSource.BYTECODE)
            .readAt("a.Users.changePassword")
            .build();

    @Test
    @DisplayName("A field and the field it must equal are each put on the whole path the create sends it at")
    void putsBothFieldsOfAnEqualityOnTheirWholePaths() {
        assertThat(RuleOnPaths.of(REPEATED, Set.of("user.password", "user.repeatPassword")).map(Rule::getValues))
                .contains(List.of("user.password"));
    }

    @Test
    @DisplayName("An equality with a field the create doesn't send is dropped")
    void dropsAnEqualityWithAFieldTheCreateDoesntSend() {
        assertThat(RuleOnPaths.of(REPEATED, Set.of("user.repeatPassword"))).isEqualTo(Optional.empty());
    }
}
