package io.github.fiftieshousewife.airgap.agent.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Settings;
import org.junit.jupiter.api.Test;

// Spring Security's password check is skipped only when the agent is told passwords=any
class PasswordsSettingTest {

    @Test
    void acceptsAnyPasswordOnlyWhenTold() {
        assertAll(
                () -> assertThat(Settings.parse(null).acceptsAnyPassword()).isFalse(),
                () -> assertThat(Settings.parse("passwords=checked").acceptsAnyPassword()).isFalse(),
                () -> assertThat(Settings.parse("run=local-start;passwords=any").acceptsAnyPassword()).isTrue(),
                () -> assertThatIllegalArgumentException().isThrownBy(() -> Settings.parse("passwords=all"))
                        .withMessageContaining("isn't any or checked"));
    }
}
