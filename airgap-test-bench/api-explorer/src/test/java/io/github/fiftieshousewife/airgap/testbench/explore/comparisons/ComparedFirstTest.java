package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A create's code values: first those the comparisons its last request met show, by the request's id, then those
// read from the class files when the try met an exception, each value once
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
                .containsExactly(Map.entry("code", List.of("LOAN", "CLIENT")));
    }

    @Test
    void takesOnlyTheComparisonsWhenTheTryMetNoException() throws IOException {
        assertThat(compared().apply(null, Set.of("code"))).containsExactly(Map.entry("code", List.of("LOAN")));
    }
}
