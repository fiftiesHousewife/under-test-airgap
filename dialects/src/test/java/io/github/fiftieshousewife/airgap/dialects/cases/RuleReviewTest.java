package io.github.fiftieshousewife.airgap.dialects.cases;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.Rule;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

// Each built-in rule is proved by a case, and each rule applied to every statement was chosen so: a rule no case
// changes a statement with may be wrong unseen, and an ungated rule can change a statement H2 already takes.
class RuleReviewTest {

    private static final List<String> DIALECTS = Arrays.asList("mysql", "oracle", "postgresql", "sqlserver", "sybase");

    @TestFactory
    Stream<DynamicTest> everyRuleChangesAStatementInACase() throws IOException, URISyntaxException {
        final List<DynamicTest> tests = new ArrayList<>();
        for (final String dialect : DIALECTS) {
            final List<Rule> rules = rules(dialect);
            final List<String> sql = sqlOfTheCases(dialect);
            rules.forEach(rule -> tests.add(DynamicTest.dynamicTest(dialect + ": " + rule, () -> assertThat(
                    sql.stream().anyMatch(each -> changes(rule, each, rules))).as("a case it changes").isTrue())));
        }
        return tests.stream();
    }

    @TestFactory
    Stream<DynamicTest> everyUngatedRuleIsReviewed() {
        return DIALECTS.stream().map(dialect -> DynamicTest.dynamicTest(dialect, () -> assertThat(
                rules(dialect).stream().filter(rule -> rule.getOnError() == 0).map(Rule::toString)
                        .collect(Collectors.toList())).containsExactlyElementsOf(reviewed(dialect))));
    }

    // Whether the rule changes the statement as written, or as the rules for every statement left it, as a rule
    // for an error is applied after those
    private static boolean changes(final Rule rule, final String sql, final List<Rule> rules) {
        String always = sql;
        for (final Rule each : rules) {
            always = each.getOnError() == 0 ? each.applyTo(always) : always;
        }
        return !rule.applyTo(sql).equals(sql) || !rule.applyTo(always).equals(always);
    }

    private static List<Rule> rules(final String dialect) throws IOException {
        return lines("/io/github/fiftieshousewife/airgap/dialects/" + dialect + "/rewrites.txt").stream()
                .map(Rule::parse).filter(Objects::nonNull).collect(Collectors.toList());
    }

    private static List<String> reviewed(final String dialect) throws IOException {
        return lines("/reviewed-ungated-rules/" + dialect + ".txt").stream()
                .filter(line -> !line.isEmpty() && !line.startsWith("#")).collect(Collectors.toList());
    }

    private static List<String> sqlOfTheCases(final String dialect) throws IOException, URISyntaxException {
        final Path folder = Paths.get(RuleReviewTest.class.getResource("/cases/" + dialect).toURI());
        final List<String> sql = new ArrayList<>();
        for (final Path file : CaseRunner.cases(folder)) {
            final ContractCase contract = ContractCase.read(file);
            sql.add(contract.getRun());
            sql.addAll(contract.getGiven());
            sql.addAll(contract.getThen());
        }
        return sql;
    }

    private static List<String> lines(final String resource) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                RuleReviewTest.class.getResourceAsStream(resource), StandardCharsets.UTF_8))) {
            return in.lines().collect(Collectors.toList());
        }
    }
}
