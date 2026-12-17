package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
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
}
