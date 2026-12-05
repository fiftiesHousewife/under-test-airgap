package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

// The class launches the application with its stand-ins as arguments and local start's own, and warns when unguarded.
class ForTestingSourceTest {

    @Test
    void launchesTheApplicationWithItsStandInsAsArguments() throws IOException {
        assertThat(ForTestingSource.of("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=0", "--name=\"a\\b\"")))
                .contains("package org.example.shop;", "public final class ShopApplicationForTesting {",
                        "{\"--server.port=0\", \"--name=\\\"a\\\\b\\\"\"}",
                        "SpringApplication.run(ShopApplication.class, withStandIns(",
                        "\"/airgap-for-testing.properties\"",
                        "io.github.fiftieshousewife.airgap.agent.Gate", "this run isn't guarded");
    }
}
