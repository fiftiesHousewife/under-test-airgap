package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnteredRecordsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("The methods a request entered are read by its id, from lines written after the record was opened")
    void readsTheMethodsEachRequestEntered() throws IOException {
        final EnteredRecords records = new EnteredRecords(folder.toFile());
        Files.write(folder.resolve(EnteredRecords.FILE), Arrays.asList(
                "{\"id\":\"run1-1\",\"methods\":[\"a.B.c(I)V\",\"a.B.d()V\"]}",
                "{\"id\":\"run1-2\",\"methods\":[\"a.E.f()V\"]}"), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        assertThat(records.ofEach(() -> "run1-1").get()).containsExactly("a.B.c(I)V", "a.B.d()V");
    }

    @Test
    @DisplayName("A request the agent kept no methods for entered none")
    void readsNoneForARequestNotKept() throws IOException {
        assertThat(new EnteredRecords(folder.toFile()).of("run1-9")).isEmpty();
    }

    private void write(final String... lines) throws IOException {
        Files.write(folder.resolve(EnteredRecords.FILE), Arrays.asList(lines), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    @Test
    @DisplayName("A line with no list of methods is skipped, and the lines after it are still read")
    void skipsALineWithNoMethods() throws IOException {
        final EnteredRecords records = new EnteredRecords(folder.toFile());
        write("{\"id\":\"run1-1\"}", "{\"id\":\"run1-2\",\"methods\":\"a.B.c()V\"}",
                "{\"id\":\"run1-3\",\"methods\":[\"a.E.f()V\"]}");
        assertThat(records.of("run1-3")).containsExactly("a.E.f()V");
    }

    @Test
    @DisplayName("Lines written after an earlier read are read by the next")
    void readsLinesWrittenAfterAnEarlierRead() throws IOException {
        final EnteredRecords records = new EnteredRecords(folder.toFile());
        write("{\"id\":\"run1-1\",\"methods\":[\"a.B.c()V\"]}");
        records.of("run1-1");
        write("{\"id\":\"run1-2\",\"methods\":[\"a.E.f()V\"]}");
        assertThat(records.of("run1-2")).containsExactly("a.E.f()V");
    }

    @Test
    @DisplayName("Only the latest requests are kept: an early one's methods are let go once many more are read")
    void keepsOnlyTheLatestRequests() throws IOException {
        final EnteredRecords records = new EnteredRecords(folder.toFile());
        final String[] lines = new String[20];
        for (int each = 0; each < lines.length; each++) {
            lines[each] = String.format(Locale.ROOT, "{\"id\":\"run1-%d\",\"methods\":[\"a.B.c()V\"]}", each);
        }
        write(lines);
        final List<String> latest = records.of("run1-19");
        assertAll(
                () -> assertThat(latest).containsExactly("a.B.c()V"),
                () -> assertThat(records.of("run1-12")).containsExactly("a.B.c()V"),
                () -> assertThat(records.of("run1-11")).isEmpty());
    }
}
