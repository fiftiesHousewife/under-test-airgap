package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

// The rules path reading writes for each endpoint of a real application: the same in two runs, each in a JVM of its
// own; the same as the approved copy; and holding each rule a person checked against the application's source. Its
// cases and approved copies live outside this repo, so it holds no application's name. Run by hand:
// -Pairgap.rulesTrial=<cases file>, with -PapproveRules to approve each endpoint's first run's rules after reading
// what changed. An approved copy marks changes only: what a rule should be is in the cases file
@EnabledIfSystemProperty(named = "airgap.rulesTrial", matches = ".+")
class TrialRulesTest {

    private static final Map<String, Path> FIRST_RUNS = new HashMap<>();

    @TestFactory
    Stream<DynamicContainer> eachEndpointsRules() throws IOException {
        final TrialCases cases = TrialCases.read(Paths.get(System.getProperty("airgap.rulesTrial")));
        Files.createDirectories(cases.file("results"));
        return cases.endpoints().stream().map(e -> DynamicContainer.dynamicContainer(e.path("name").asText(),
                tests(cases, e)));
    }

    private static Stream<DynamicTest> tests(final TrialCases cases, final JsonNode endpoint) {
        final String name = endpoint.path("name").asText();
        final Path results = cases.file("results");
        final Path approved = cases.file("approved");
        return Stream.of(
                DynamicTest.dynamicTest("the same rules in two runs", () -> assertThat(
                        Files.readAllBytes(first(cases, endpoint))).isEqualTo(Files.readAllBytes(
                        RulesWriting.rules(cases, endpoint, results.resolve(name + "-again.paths"))))),
                DynamicTest.dynamicTest("the approved rules", () -> assertThat(
                        approvedChanges(approved, name, first(cases, endpoint))).isEmpty()),
                DynamicTest.dynamicTest("each rule checked against the source", () -> assertThat(
                        ExpectedRules.unmet(endpoint, first(cases, endpoint))).isEmpty()));
    }

    // Each endpoint's first run, written once and read by each test
    private static Path first(final TrialCases cases, final JsonNode endpoint)
            throws IOException, InterruptedException {
        final String name = endpoint.path("name").asText();
        if (!FIRST_RUNS.containsKey(name)) {
            FIRST_RUNS.put(name, RulesWriting.rules(cases, endpoint, cases.file("results").resolve(name + ".paths")));
        }
        return FIRST_RUNS.get(name);
    }

    private static List<String> approvedChanges(final Path folder, final String name, final Path rules)
            throws IOException {
        final Path approved = folder.resolve(name + ".rules.json");
        if (Boolean.getBoolean("airgap.approveRules")) {
            Files.createDirectories(folder);
            Files.copy(rules, approved, StandardCopyOption.REPLACE_EXISTING);
        }
        return Files.exists(approved)
                ? RuleChanges.between(approved, rules)
                : Collections.singletonList("no approved copy: " + approved);
    }
}
