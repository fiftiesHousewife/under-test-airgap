package io.github.fiftieshousewife.airgap.testbench.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.standins.mail.KeptMail;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The class launches the application through its own main method, as the test bench did, with its stand-ins as
// arguments and the test bench's own, keeps the context that main starts, and warns when unguarded. The tests start it
// on a port the system chooses.
class ForTestingSourceTest {

    @Test
    void launchesTheApplicationThroughItsMainWithItsStandInsAsArguments() {
        final Map<String, String> files = ForTestingSource.files("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=0", "--name=\"a\\b\""), List.of());
        assertAll(
                () -> assertThat(files).containsOnlyKeys("org/example/shop/ShopApplicationForTesting.java",
                        "org/example/shop/AirgapRunning.java", "org/example/shop/AirgapStarted.java",
                        "org/example/shop/AirgapOutput.java"),
                () -> assertThat(files.get("org/example/shop/ShopApplicationForTesting.java"))
                        .contains("package org.example.shop;", "public final class ShopApplicationForTesting {",
                                "{\"--server.port=0\", \"--name=\\\"a\\\\b\\\"\"}",
                                "mainCalled(withStandIns(args.length == 0 ? ARGUMENTS : args));",
                                "ShopApplication.main(arguments);", "return AirgapStarted.started();",
                                "failed = startFailed;", "AirgapOutput.consoleToFile();",
                                "\"/airgap-for-testing.properties\"",
                                "io.github.fiftieshousewife.airgap.agent.Gate", "this run isn't guarded")
                        .doesNotContain("AirgapChangelogs", "SpringApplication.run("),
                () -> assertThat(files.get("org/example/shop/AirgapRunning.java"))
                        .contains("standIn(STARTED_COPIES, \"restoreEach\")", "standIn(TABLE_DATA, \"load\", (Object)"
                                + " data)", "io.github.fiftieshousewife.airgap.dialects.jdbc.StartedCopies"));
    }

    @Test
    void keepsTheContextAndSendsTheConsoleToAFileBesideIt() {
        final Map<String, String> files = ForTestingSource.files("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=0"), List.of());
        assertAll(
                () -> assertThat(files.get("org/example/shop/AirgapStarted.java"))
                        .contains("implements ApplicationContextInitializer<ConfigurableApplicationContext>"),
                () -> assertThat(files.get("org/example/shop/AirgapOutput.java"))
                        .contains("System.getProperty(OUTPUT_PROPERTY)", "\"airgap/application-output.log\"",
                                "System.setOut(output);"));
    }

    @Test
    void startsEachMailStandInBeforeTheApplicationStartsAndNoneWhereNoSettingHoldsOne() {
        final String withMail = ForTestingSource.files("org.example.shop.ShopApplication", List.of(),
                List.of(KeptMail.SETTING + "mail")).get("org/example/shop/ShopApplicationForTesting.java");
        final String without = ForTestingSource.files("org.example.shop.ShopApplication", List.of(), List.of())
                .get("org/example/shop/ShopApplicationForTesting.java");
        assertAll(
                () -> assertThat(withMail).contains("import io.github.fiftieshousewife.airgap.standins.mail.KeptMail;",
                        "KeptMail.started(standIns());\n        mainCalled("),
                () -> assertThat(without).doesNotContain("KeptMail"));
    }

    @Test
    void makesEachStandInDatabaseFromItsChangelogBeforeTheApplicationStarts() {
        final Map<String, String> files = ForTestingSource.files("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=0"), List.of(ChangelogsSource.PREFIX + "db"));
        assertAll(
                () -> assertThat(files.get("org/example/shop/ShopApplicationForTesting.java"))
                        .contains("AirgapChangelogs.migrated(standIns());\n        mainCalled("),
                () -> assertThat(files.get("org/example/shop/AirgapChangelogs.java")).contains(
                        "package org.example.shop;", "import liquibase.Liquibase;", "\"airgap.changelog.\"",
                        "\"/changelog.sql\"", "new H2Database()", "\"airgap.seed-rows\"", "\"!airgap-seed\"",
                        "\"liquibase.analytics.enabled\", \"false\"", ".update("));
    }

    @Test
    void startsTheTestsApplicationOnAPortTheSystemChooses() {
        final Map<String, String> files = ForTestingSource.files("org.example.shop.ShopApplication",
                Arrays.asList("--server.port=8080"), List.of());
        assertThat(files.get("org/example/shop/ShopApplicationForTesting.java")).contains(
                "return start(onAnyPort(ARGUMENTS));",
                ".filter(each -> !each.startsWith(\"--server.port=\"))", "Stream.of(\"--server.port=0\")");
    }
}
