package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Tag("no-sandbox")
@Timeout(240)
@SuppressFBWarnings(value = "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING",
        justification = "A query of the test's own database, built with Sql from its own names")
class KeysAtOneTest {

    private static final int CEILING = 0;

    @Test
    @DisplayName("The same creates succeed whether every table's keys start at 1 or each table's at its own hundred")
    void makesTheSameCreatesWhateverTheKeysStartAt(@TempDir final Path atOne, @TempDir final Path atHundreds)
            throws IOException, SQLException, InterruptedException {
        final Set<String> fromOne = succeeded(CreatesOnLending.run(new SmallLending(), atOne));
        final SmallLending hundreds = OwnHundreds.of(new SmallLending());
        final Set<String> fromHundreds = succeeded(CreatesOnLending.run(hundreds, atHundreds));
        final Set<String> differing = new TreeSet<>(fromOne);
        differing.addAll(fromHundreds);
        differing.removeIf(create -> fromOne.contains(create) && fromHundreds.contains(create));

        assertAll(
                () -> assertThat(fromOne).contains("POST /api/loans"),
                () -> assertThat(hundreds.rows(Sql.of("SELECT {} FROM {}", Sql.name("id"), Sql.name("m_loan"))
                                .toString(), "m_loan"))
                        .isNotEmpty()
                        .allSatisfy(row -> assertThat(((Number) row.get("m_loan.id")).longValue())
                                .isGreaterThanOrEqualTo(100L)),
                () -> assertThat(differing).as("the creates that succeeded with only one start of the keys")
                        .hasSizeLessThanOrEqualTo(CEILING));
    }

    private static Set<String> succeeded(final Map<String, Next> ends) {
        return ends.entrySet().stream()
                .filter(end -> end.getValue().getStep() == Next.Step.SUCCEEDED)
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
