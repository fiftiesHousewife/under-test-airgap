package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The data's folder and logs beside the report, each state a line naming its table, and an earlier run's cleared;
// and a state's numbers as ranges, and as a condition on a row's number
class DataFolderTest {

    @Test
    void logsEachStateBesideTheReportAndClearsAnEarlierRun(@TempDir final Path folder) throws IOException {
        final File log = folder.resolve("calls-data.jsonl").toFile();
        Files.createDirectories(folder.resolve("calls-data/bank/notes"));
        final boolean cleared = DataFolder.cleared(DataFolder.beside(log), log);
        DataFolder.logged(Arrays.asList("bank/notes@1-2", "bank/~schema@0"), log);
        assertAll(
                () -> assertThat(cleared).isTrue(),
                () -> assertThat(folder.resolve("calls-data")).doesNotExist(),
                () -> assertThat(DataFolder.startOf(log)).hasName("calls-data-start.jsonl"),
                () -> assertThat(DataFolder.beside(new File("other"))).hasName("other-folder"),
                () -> assertThat(new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8)).isEqualTo(
                        "{\"table\":\"notes\",\"data\":\"bank/notes@1-2\"}\n"
                                + "{\"table\":\"~schema\",\"data\":\"bank/~schema@0\"}\n"));
    }

    @Test
    void writesNumbersAsRangesAndRangesAsACondition() {
        assertAll(
                () -> assertThat(Ranges.of(Arrays.asList(1L, 2L, 3L, 5L, 7L, 8L))).isEqualTo("1-3,5,7-8"),
                () -> assertThat(Ranges.condition(Sql.plain("N"), "1-3,5")).hasToString(
                        "(CAST(N AS BIGINT) BETWEEN 1 AND 3 OR CAST(N AS BIGINT) BETWEEN 5 AND 5)"),
                () -> assertThat(Ranges.condition(Sql.plain("N"), "")).hasToString("1 = 0"));
    }
}
