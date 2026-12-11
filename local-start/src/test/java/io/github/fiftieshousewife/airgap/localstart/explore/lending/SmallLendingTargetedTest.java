package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

// The explorer sends only the routes the settings list, with the creates an earlier run's prerequisite map names as
// the makers of the rows they wait on, and the makers those need
@Tag("no-sandbox")
@Timeout(300)
class SmallLendingTargetedTest {

    private static final String TARGET = "GET /api/loans/external-id/{loanExternalId}";

    @Test
    void sendsOnlyTheTargetAndTheCreatesItNeeds(@TempDir final Path folder) throws IOException, InterruptedException {
        try (InputStream map = SmallLendingTargetedTest.class.getResourceAsStream("prerequisite-map.json")) {
            Files.copy(Objects.requireNonNull(map), folder.resolve("prerequisite-map.json"));
        }
        TestApplications.explore(folder, null, new SmallLending("GET /loans/external-id/{loanExternalId}"));
        final List<Map<?, ?>> tries = Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8)
                .stream().map(line -> (Map<?, ?>) JsonText.parse(line)).filter(line -> line.containsKey("status"))
                .collect(Collectors.toList());
        assertAll(
                () -> assertThat(tries.stream().map(SmallLendingTargetedTest::route).distinct())
                        .containsExactlyInAnyOrder("POST /api/clients", "POST /api/loanproducts", "POST /api/loans",
                                TARGET),
                () -> assertThat(tries.stream().filter(each -> ((Number) each.get("status")).intValue() == 200)
                        .map(SmallLendingTargetedTest::route)).contains(TARGET));
    }

    private static String route(final Map<?, ?> tried) {
        return String.format(Locale.ROOT, "%s %s", tried.get("method"), tried.get("path"));
    }
}
