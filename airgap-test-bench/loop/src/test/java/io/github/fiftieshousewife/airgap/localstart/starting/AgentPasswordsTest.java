package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Airgap's agent in a start's command, and no other agent there, skips Spring Security's password check only when the
// explorer's settings say passwords: any
class AgentPasswordsTest {

    private static final List<String> START = Arrays.asList("java", "-javaagent:jacoco.jar=destfile=jacoco.exec",
            "-javaagent:airgap.jar=report=calls.jsonl;run=local-start", "-cp", "app.jar", "com.example.Main");

    private static ExploreSettings explore(final String passwords) {
        final Map<String, Object> read = new HashMap<>();
        read.put("base", "http://localhost:8080");
        if (passwords != null) {
            read.put("passwords", passwords);
        }
        return ExploreSettings.of(read);
    }

    @Test
    void tellsTheAgentToAcceptAnyPasswordOnlyWhenTheSettingsSaySo() {
        assertAll(
                () -> assertThat(AgentPasswords.in(explore("any").isAnyPassword(), START)).containsExactly("java",
                        "-javaagent:jacoco.jar=destfile=jacoco.exec",
                        "-javaagent:airgap.jar=report=calls.jsonl;run=local-start;passwords=any", "-cp", "app.jar",
                        "com.example.Main"),
                () -> assertThat(AgentPasswords.in(explore("checked").isAnyPassword(), START)).isEqualTo(START),
                () -> assertThat(AgentPasswords.in(explore(null).isAnyPassword(), START)).isEqualTo(START),
                () -> assertThatIllegalArgumentException().isThrownBy(() -> explore("none"))
                        .withMessageContaining("any or checked"));
    }
}
