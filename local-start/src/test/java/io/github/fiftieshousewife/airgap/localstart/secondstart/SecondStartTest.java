package io.github.fiftieshousewife.airgap.localstart.secondstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.TestFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The application started again alone: a column whose values differ between the starts is left out of the start
// check, a table holding another number of rows isn't checked, and the explorer's files are where they were
class SecondStartTest {

    private static final String JOBS = "\"AIRGAP_ROW\",\"id\",\"name\",\"started\"\n";

    // One start's files in the folder: its start log and each table's rows
    private static void started(final Path folder, final String jobs, final String clients) throws IOException {
        Files.write(folder.resolve("calls-data-start.jsonl"), Arrays.asList(
                "{\"table\":\"jobs\",\"data\":\"bank/jobs@1-2\"}", "{\"table\":\"clients\",\"data\":\"bank/clients@"
                        + clients + "\"}", "{\"table\":\"offices\",\"data\":\"bank/offices@\"}"),
                StandardCharsets.UTF_8);
        TestFiles.write(folder.resolve("calls-data/bank/jobs/1.csv"), jobs);
        TestFiles.write(folder.resolve("calls-data/bank/clients/1.csv"),
                "\"AIRGAP_ROW\",\"id\"\n\"1\",\"5\"\n\"2\",\"6\"\n");
        Files.write(folder.resolve("start.log"), "started".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void leavesOutColumnsSetAtEachStartAndTablesStartingOtherwise(@TempDir final Path folder)
            throws IOException, InterruptedException {
        started(folder, JOBS + "\"1\",\"1\",\"close\",\"10:00\"\n\"2\",\"2\",\"open\",\n", "1-2");
        Files.write(folder.resolve("calls-tables.json"), ("{\"tables\":[{\"database\":\"bank\",\"table\":\"jobs\"},"
                + "{\"database\":\"bank\",\"table\":\"clients\"}]}").getBytes(StandardCharsets.UTF_8));
        final List<String> rows = SecondStart.after(folder.toFile(),
                () -> started(folder, JOBS + "\"1\",\"2\",\"open\",\n\"2\",\"1\",\"close\",\"11:30\"\n", "1"));
        assertAll(
                () -> assertThat(StartChecks.checked(folder.resolve("calls-data-start.jsonl").toFile(),
                        Arrays.asList("bank/jobs@1-2", "bank/clients@1-2", "bank/offices@")))
                        .containsExactly("bank/jobs@1-2;started", "bank/offices@"),
                () -> assertThat(rows).containsExactly("A second start: 1 columns set at each start left out of the"
                        + " start check, 1 tables starting otherwise not checked"),
                () -> assertThat(folder.resolve("calls-data/bank/jobs/1.csv")).content().contains("10:00"),
                () -> assertThat(folder.resolve("second-start/calls-data/bank/jobs/1.csv")).content()
                        .contains("11:30"),
                () -> assertThat(folder.resolve("start.log")).exists(),
                () -> assertThat(folder.toFile().list()).doesNotContainSequence("first-start"));
    }

    @Test
    void keepsTheSchemasTheFirstRunInferredWhateverTheSecondStartInfers(@TempDir final Path folder)
            throws IOException, InterruptedException {
        started(folder, JOBS, "1-2");
        TestFiles.write(folder.resolve("schemas/bank.sql"), "CREATE TABLE jobs (id integer, started time);");
        SecondStart.after(folder.toFile(), () -> {
            started(folder, JOBS, "1-2");
            TestFiles.write(folder.resolve("schemas/bank.sql"), "CREATE TABLE jobs (id integer);");
        });
        assertThat(folder.resolve("schemas/bank.sql")).content().contains("started time");
    }

    @Test
    void comparesEveryColumnWhenTheSecondStartKeptNoTables(@TempDir final Path folder)
            throws IOException, InterruptedException {
        started(folder, JOBS, "1-2");
        assertThat(SecondStart.after(folder.toFile(), () -> { })).containsExactly(
                "The second start kept no tables: the start check compares every column");
    }

    @Test
    void startsNothingWhenTheExplorerKeptNoStart(@TempDir final Path folder)
            throws IOException, InterruptedException {
        assertThat(SecondStart.after(folder.toFile(), () -> {
            throw new IllegalStateException("started");
        })).isEmpty();
    }
}
