package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// The explorer sends only the routes the settings list, after the creates in the order of the tables, which make the
// rows the routes wait on, and the commands on rows the creates send to put a row in the state a create needs
@Tag("no-sandbox")
@Timeout(300)
class SmallLendingTargetedTest {

    private static final String TARGET = "GET /api/loans/external-id/{loanExternalId}";
    private static final String COMMAND = "POST /api/savingsaccounts/{accountId}";

    @Test
    void sendsOnlyTheTargetAfterTheCreates(@TempDir final Path folder) throws IOException, InterruptedException {
        final List<Map<?, ?>> tries = LendingDatabase.explored(
                new SmallLending("GET /loans/external-id/{loanExternalId}"), folder);
        assertAll(
                () -> assertThat(tries.stream().map(SmallLendingTargetedTest::route).distinct()
                        .filter(route -> !route.startsWith("POST ") || route.endsWith("}")))
                        .containsExactly(COMMAND, TARGET),
                () -> assertThat(tries.stream().filter(each -> ((Number) each.get("status")).intValue() == 200)
                        .map(SmallLendingTargetedTest::route)).contains(TARGET));
    }

    private static String route(final Map<?, ?> tried) {
        return String.format(Locale.ROOT, "%s %s", tried.get("method"), tried.get("path"));
    }
}
