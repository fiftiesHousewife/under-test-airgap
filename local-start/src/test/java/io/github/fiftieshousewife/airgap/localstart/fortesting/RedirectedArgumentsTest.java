package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RedirectedArgumentsTest {

    private static final String ORDERS = "{\"systems\": [{\"id\": \"orders\", \"addresses\":"
            + " [\"jdbc:postgresql://db.example.invalid:5432/orders\"], \"approach\": \"%s\"}]}";

    @Test
    void givesASettingHoldingOnlyTheHostTheStandInsOwnHost(@TempDir final Path folder) throws IOException {
        final List<Resource> files = Collections.singletonList(new Resource("application.properties",
                "tenant.host=db.example.invalid\nspring.datasource.url="
                        + "jdbc:postgresql://db.example.invalid:5432/orders\n"));
        assertAll(
                () -> assertThat(RedirectedArguments.of(LocalStartSettings.parse(String.format(Locale.ROOT, ORDERS,
                        "h2-in-dialect"), folder.toFile()), files, Collections.emptyMap())).containsExactly(
                                "--spring.datasource.url=jdbc:postgresql://orders.airgap.invalid:5432/orders",
                                "--tenant.host=orders.airgap.invalid"),
                () -> assertThat(RedirectedArguments.of(LocalStartSettings.parse(String.format(Locale.ROOT, ORDERS,
                        "in-process-server"), folder.toFile()), files, Collections.emptyMap())).isEmpty(),
                () -> assertThat(RedirectedArguments.springSettings(null, folder.toFile())).isEmpty());
    }
}
