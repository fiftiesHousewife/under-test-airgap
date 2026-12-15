package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Airgap's agent in a start's command, and no other agent there, is given the addresses of the systems kept refused
class AgentNeverTest {

    private static final List<String> START = Arrays.asList("java", "-javaagent:jacoco.jar=destfile=jacoco.exec",
            "-javaagent:airgap.jar=report=calls.jsonl;run=local-start", "-cp", "app.jar", "com.example.Main");

    @TempDir
    Path folder;

    private LocalStartSettings settings(final String systems) throws IOException {
        return LocalStartSettings.parse("{\"systems\": [" + systems + "]}", folder.toFile());
    }

    @Test
    void namesEachKeptRefusedAddressOnlyInAirgapsAgent() throws IOException {
        final LocalStartSettings kept = settings("{\"id\": \"mail\", \"addresses\": [\"localhost:3025\","
                + " \"smtp.example.com\"], \"approach\": \"keep-refused\"}, {\"id\": \"prices\", \"addresses\":"
                + " [\"prices.example.com:443\"], \"approach\": \"recorded-responses\"}");

        assertAll(
                () -> assertThat(AgentNever.in(kept, START)).containsExactly("java",
                        "-javaagent:jacoco.jar=destfile=jacoco.exec",
                        "-javaagent:airgap.jar=report=calls.jsonl;run=local-start;never=localhost:3025,"
                                + "smtp.example.com",
                        "-cp", "app.jar", "com.example.Main"),
                () -> assertThat(AgentNever.in(settings(""), START)).isEqualTo(START));
    }
}
