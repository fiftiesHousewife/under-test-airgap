package io.github.fiftieshousewife.airgap.dialects.cases;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// Each dialect's common functions and operators, in census/<dialect>-functions.txt, each sent through the dialect's
// rules to H2 and prepared, as an application's statement is in the loop's check: those H2 can't take are exactly
// census/<dialect>-missing.txt, so a function a rule now handles, or one newly missing after an H2 upgrade, shows here
// before an application's run finds it. A dialect with no census yet is skipped.
class FunctionCensusTest {

    private static List<String> lines(final String name) throws IOException {
        try (InputStream in = FunctionCensusTest.class.getResourceAsStream(name)) {
            if (in == null) {
                return new ArrayList<>();
            }
            try (Scanner all = new Scanner(in, StandardCharsets.UTF_8.name())) {
                return all.useDelimiter("\\A").next().lines()
                        .filter(line -> !line.isBlank() && !line.startsWith("#")).collect(Collectors.toList());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"postgresql", "oracle", "sqlserver", "sybase", "mysql"})
    void theStatementsH2CantTakeAreTheApprovedOnes(final String dialect, @TempDir final Path folder) throws Exception {
        final List<String> census = lines("/census/" + dialect + "-functions.txt");
        final Path statements = Files.write(folder.resolve("census.tsv"), IntStream.range(0, census.size())
                .mapToObj(index -> index + "\t" + census.get(index)).collect(Collectors.toList()),
                StandardCharsets.UTF_8);
        final Path checked = folder.resolve("checked.tsv");
        StatementCheck.main(dialect, "-", "-", statements.toString(), checked.toString());
        final List<String> missing = new ArrayList<>();
        Files.readAllLines(checked, StandardCharsets.UTF_8).stream().skip(1).map(line -> line.split("\t", 3))
                .filter(verdict -> !"0".equals(verdict[1]))
                .forEach(verdict -> missing.add(census.get(Integer.parseInt(verdict[0])) + "\t" + verdict[2]));
        assertThat(missing).containsExactlyElementsOf(lines("/census/" + dialect + "-missing.txt"));
    }
}
