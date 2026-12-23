package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.record.AgentComparisons;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A create's rules from its code: first the values the comparisons its last request met show, by the request's
// id, then the values read from the class files, as values to try, when the try met an exception
class ComparedFirstTest {

    private static final String AFTER_TODAY = "{\"id\": \"%s\", \"at\": \"a.B.c:1\", \"kind\": \"isAfter\","
            + " \"read\": \"getActivationDate\", \"values\": [\"%s\", \"2026-12-12\"], \"outcome\": \"%s\"}";

    @TempDir
    Path folder;

    private AgentComparisons agent;

    private ComparedFirst compared() throws IOException {
        final ServerFaults faults = new ServerFaults(folder.toFile());
        final ComparisonRecords records = new ComparisonRecords(folder.toFile());
        final String id = faults.nextId(Map.of("code", "m-1"));
        written(String.format(Locale.ROOT,
                "{\"id\": \"%s\", \"at\": \"a.B.c:1\", \"kind\": \"equals\", \"values\": [\"m-1\", \"LOAN\"]}", id));
        return new ComparedFirst((ignored, ignoredNames) -> Map.of("code", List.of("CLIENT", "LOAN")), faults, records);
    }

    @Test
    void takesTheLastRequestsComparisonsFirstThenTheClassFiles() throws IOException {
        assertThat(compared().apply(new Fault("", "x.Thrown", "a.B.c:1"), Set.of("code")))
                .extracting(Rule::getKeyword, Rule::getValues, Rule::getSource).containsExactly(
                        tuple("examples", List.of("LOAN"), RuleSource.COMPARISON),
                        tuple("examples", List.of("CLIENT", "LOAN"), RuleSource.BYTECODE));
    }

    @Test
    void takesOnlyTheComparisonsWhenTheTryMetNoException() throws IOException {
        assertThat(compared().apply(null, Set.of("code"))).extracting(Rule::getValues)
                .containsExactly(List.of("LOAN"));
    }

    @Test
    void givesNoValueFromACheckAnEarlierTryOfTheCreateGotPastTheSameWay() throws IOException {
        final ServerFaults faults = new ServerFaults(folder.toFile());
        final ComparedFirst compared = new ComparedFirst((ignored, ignoredNames) -> Map.of(), faults,
                new ComparisonRecords(folder.toFile()));
        tried(faults.nextId(Map.of("code", "m-1")), "a.B.c:1", "a.B.saved:9");
        compared.apply(null, Set.of("code"));
        tried(faults.nextId(Map.of("code", "m-1")), "a.B.c:1", "a.B.other:5");
        assertThat(compared.apply(null, Set.of("code"))).extracting(Rule::getValues)
                .containsExactly(List.of("a.B.other:5"));
    }

    @Test
    void givesTheDateAnEarlierTryGotPastACheckWithWhereThisTryCameOutOtherwise() throws IOException {
        final ServerFaults faults = new ServerFaults(folder.toFile());
        final ComparedFirst compared = new ComparedFirst((ignored, ignoredNames) -> Map.of(), faults,
                new ComparisonRecords(folder.toFile()));
        final String first = faults.nextId(Map.of("activationDate", "2026-12-01"));
        written(String.format(Locale.ROOT, AFTER_TODAY, first, "2026-12-01", "false"));
        written(String.format(Locale.ROOT, "{\"id\": \"%s\", \"at\": \"a.B.saved:9\", \"kind\": \"equals\","
                + " \"values\": [\"x\", \"y\"], \"outcome\": \"false\"}", first));
        compared.apply(null, Set.of("activationDate"));
        written(String.format(Locale.ROOT, AFTER_TODAY, faults.nextId(Map.of("activationDate", "2026-12-13")),
                "2026-12-13", "true"));
        assertThat(compared.apply(null, Set.of("activationDate")))
                .extracting(rule -> rule.getFieldPath().getText(), Rule::getKeyword, Rule::getValues)
                .containsExactly(tuple("activationDate", "examples", List.of("2026-12-01")));
    }

    private void tried(final String id, final String... places) throws IOException {
        for (final String place : places) {
            written(String.format(Locale.ROOT, "{\"id\": \"%s\", \"at\": \"%s\", \"kind\": \"equals\","
                    + " \"values\": [\"m-1\", \"%s\"], \"outcome\": \"false\"}", id, place, place));
        }
    }

    private void written(final String line) throws IOException {
        if (agent == null) {
            agent = new AgentComparisons(folder);
        }
        final Map<String, Object> compared = new HashMap<>();
        ((Map<?, ?>) JsonText.parse(line)).forEach((k, v) -> compared.put(String.valueOf(k), v));
        agent.kept(String.valueOf(compared.remove("id")), compared);
    }
}
