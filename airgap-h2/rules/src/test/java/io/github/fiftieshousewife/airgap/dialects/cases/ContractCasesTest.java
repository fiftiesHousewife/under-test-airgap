package io.github.fiftieshousewife.airgap.dialects.cases;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Each built-in dialect's rules keep their contract, one case a rule, in src/test/resources/cases/<dialect>/, as
 * CaseRunner checks a project's own: a test for each case.
 */
class ContractCasesTest {

    @TestFactory
    Stream<DynamicTest> everyCaseOfEveryDialect() throws IOException, URISyntaxException {
        final Path cases = Paths.get(ContractCasesTest.class.getResource("/cases").toURI());
        final List<DynamicTest> tests = new ArrayList<>();
        try (Stream<Path> dialects = Files.list(cases)) {
            for (final Path dialect : dialects.sorted().collect(Collectors.toList())) {
                for (final Path file : CaseRunner.cases(dialect)) {
                    final ContractCase contract = ContractCase.read(file);
                    tests.add(DynamicTest.dynamicTest(dialect.getFileName() + ": " + contract.getName(),
                            () -> assertThat(CaseRunner.check(Dialect.named(dialect.getFileName().toString(), null),
                                    contract)).as("why the case doesn't hold").isNull()));
                }
            }
        }
        return tests.stream();
    }
}
