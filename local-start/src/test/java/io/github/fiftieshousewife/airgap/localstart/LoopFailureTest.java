package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A fault in the loop fails it with a message naming failure.txt, made with its folder, which holds the stack and each
// cause's, and names where in airgap it was thrown; the loop's own message to a person passes as it is.
class LoopFailureTest {

    @TempDir
    File folder;

    @Test
    void writesTheStackOfAFaultAndNamesTheFile() throws IOException {
        final File file = new File(new File(folder, "local-start"), LoopFailure.FILE);
        final Throwable told = catchThrowable(() -> LoopFailure.kept(folder, () -> {
            throw new IllegalStateException("airgap: the start task doesn't run with the agent");
        }));
        final Throwable failed = catchThrowable(() -> LoopFailure.kept(file.getParentFile(), () -> {
            throw new IllegalArgumentException("outer", new IndexOutOfBoundsException("Index 0 out of bounds"));
        }));
        final String stack = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(failed).hasMessageContaining(file.toString()).hasMessageContaining("outer")
                        .hasMessageContaining(" at io.github.fiftieshousewife.airgap.localstart.LoopFailureTest"),
                () -> assertThat(told).hasMessage("airgap: the start task doesn't run with the agent"),
                () -> assertThat(stack).contains("java.lang.IllegalArgumentException: outer",
                        "Caused by: java.lang.IndexOutOfBoundsException: Index 0 out of bounds",
                        "\tat io.github.fiftieshousewife.airgap.localstart.LoopFailureTest"));
    }
}
