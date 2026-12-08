package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.SchemaKeys;
import org.junit.jupiter.api.Test;

// Every explore setting the reader accepts is in the schema and named in the guide, and the schema has no other
class ExploreSettingsKeysTest {

    @Test
    void matchTheSchemaAndTheGuide() {
        assertAll(
                () -> assertThat(SchemaKeys.at("properties", "explore")).isEqualTo(
                        SchemaKeys.sorted(ExploreSettings.KEYS)),
                () -> assertThat(SchemaKeys.notInTheGuide(ExploreSettings.KEYS)).isEmpty());
    }
}
