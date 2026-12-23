package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.ReportSchema;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RequestFilesTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("Keeps the values only at the places the explorer listed for the request")
    void keepsValuesOnlyWhereTheExplorerWantsThem() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = ComparisonsTest.rewritten(Product.class);
        Files.createDirectories(folder.resolve("calls-comparisons"));
        Files.write(folder.resolve("calls-comparisons").resolve("r6.wanted"),
                List.of(Product.class.getName() + ".failures:27#0"), StandardCharsets.UTF_8);
        ComparisonsTest.inRequest("r6", () -> ComparisonsTest.failures(rewritten));
        assertThat(RecordedLines.ofAll(folder)).filteredOn(line -> line.contains("\"values\":["))
                .singleElement(InstanceOfAssertFactories.STRING)
                .contains("\"kind\":\"equals\"");
    }

    @Test
    @DisplayName("Keeps nothing for a request whose id isn't a plain name, so no id names a file elsewhere")
    void keepsNoFileForAnIdThatIsNoPlainName() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = ComparisonsTest.rewritten(Product.class);
        ComparisonsTest.inRequest("../r7", () -> ComparisonsTest.failures(rewritten));
        assertThat(folder.resolve("calls-comparisons")).doesNotExist();
    }

    @Test
    @DisplayName("Each line of the table and of a request's file matches its schema")
    void eachLineMatchesItsSchema() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = ComparisonsTest.rewritten(Product.class);
        ComparisonsTest.inRequest("r8", () -> ComparisonsTest.failures(rewritten));
        final ReportSchema table = new ReportSchema("airgap.comparisonPlacesSchema");
        final ReportSchema outcomes = new ReportSchema("airgap.comparisonsSchema");
        assertThat(Stream.concat(
                        Files.readAllLines(folder.resolve("calls-comparison-places.jsonl")).stream()
                                .flatMap(line -> table.problems(line).stream()),
                        Files.readAllLines(folder.resolve("calls-comparisons").resolve("r8.jsonl")).stream()
                                .flatMap(line -> outcomes.problems(line).stream()))
                .collect(Collectors.toList())).isEmpty();
    }
}
