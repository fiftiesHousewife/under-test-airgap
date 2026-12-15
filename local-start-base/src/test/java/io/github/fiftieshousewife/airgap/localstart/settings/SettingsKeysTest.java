package io.github.fiftieshousewife.airgap.localstart.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// Every key the settings readers accept is in the schema and named in the guide, and the schema has no other
class SettingsKeysTest {

    @Test
    void theSettingsAndEachSystemMatchTheSchemaAndTheGuide() {
        assertAll(
                () -> assertThat(SchemaKeys.at()).isEqualTo(SchemaKeys.sorted(LocalStartSettings.KEYS)),
                () -> assertThat(SchemaKeys.at("$defs", "system")).isEqualTo(SchemaKeys.sorted(ExternalSystem.KEYS)),
                () -> assertThat(SchemaKeys.notInTheGuide(LocalStartSettings.KEYS)).isEmpty(),
                () -> assertThat(SchemaKeys.notInTheGuide(ExternalSystem.KEYS)).isEmpty());
    }
}
