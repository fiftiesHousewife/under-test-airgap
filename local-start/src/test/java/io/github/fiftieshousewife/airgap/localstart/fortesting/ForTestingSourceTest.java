package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The class launches the application with its stand-ins as arguments and local start's own, and warns when unguarded.
class ForTestingSourceTest {

    @Test
    void launchesTheApplicationWithItsStandInsAsArguments() {
        assertThat(ForTestingSource.of("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=0", "--name=\"a\\b\""), false))
                .contains("package org.example.shop;", "public final class ShopApplicationForTesting {",
                        "{\"--server.port=0\", \"--name=\\\"a\\\\b\\\"\"}",
                        "copies(\"restoreEach\")",
                        "SpringApplication.run(ShopApplication.class, withStandIns(",
                        "\"/airgap-for-testing.properties\"",
                        "io.github.fiftieshousewife.airgap.agent.Gate", "this run isn't guarded",
                        "io.github.fiftieshousewife.airgap.dialects.jdbc.StartedCopies")
                .doesNotContain("AirgapChangelogs");
    }

    @Test
    void makesEachStandInDatabaseFromItsChangelogBeforeTheApplicationStarts() {
        final Map<String, String> files = ForTestingSource.files("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=0"), true);
        assertAll(
                () -> assertThat(files.get("org/example/shop/ShopApplicationForTesting.java"))
                        .contains("AirgapChangelogs.migrated(standIns());\n        return SpringApplication.run("),
                () -> assertThat(files.get("org/example/shop/AirgapChangelogs.java")).contains(
                        "package org.example.shop;", "import liquibase.Liquibase;", "\"airgap.changelog.\"",
                        "\"/changelog.sql\"", "new H2Database()", "\"airgap.seed-rows\"", "\"!airgap-seed\"",
                        "\"liquibase.analytics.enabled\", \"false\"", ".update("));
    }
}
