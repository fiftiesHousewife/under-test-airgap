package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A create's rules from its code: first the values the comparisons its last request met show, by the request's
// id, then the values read from the class files, as values to try, when the try met an exception
class ComparedFirstTest {

    @TempDir
    Path folder;

    private ComparedFirst compared() throws IOException {
        final ServerFaults faults = new ServerFaults(folder.toFile());
        final ComparisonRecords records = new ComparisonRecords(folder.toFile());
        final String id = faults.nextId(Map.of("code", "m-1"));
        Files.write(new File(folder.toFile(), "calls-comparisons.jsonl").toPath(), String.format(Locale.ROOT,
                "{\"id\": \"%s\", \"at\": \"a.B.c:1\", \"kind\": \"equals\", \"values\": [\"m-1\", \"LOAN\"]}%n", id)
                .getBytes(StandardCharsets.UTF_8));
        return new ComparedFirst((ignored, ignoredNames) -> Map.of("code", List.of("CLIENT", "LOAN")), faults, records);
    }

    @Test
    void takesTheLastRequestsComparisonsFirstThenTheClassFiles() throws IOException {
        assertThat(compared().apply(new Fault("", "x.Thrown", "a.B.c:1"), Set.of("code")))
                .extracting(Rule::getKeyword, Rule::getValues, Rule::getEvidence).containsExactly(
                        tuple("examples", List.of("LOAN"), Evidence.COMPARISON),
                        tuple("examples", List.of("CLIENT", "LOAN"), Evidence.BYTECODE));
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

    private void tried(final String id, final String... places) throws IOException {
        for (final String place : places) {
            Files.write(new File(folder.toFile(), "calls-comparisons.jsonl").toPath(), String.format(Locale.ROOT,
                    "{\"id\": \"%s\", \"at\": \"%s\", \"kind\": \"equals\", \"values\": [\"m-1\", \"%s\"],"
                            + " \"outcome\": \"false\"}%n", id, place, place).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
    }
}
