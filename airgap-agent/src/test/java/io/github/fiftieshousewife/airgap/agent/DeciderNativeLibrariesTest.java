package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Native libraries are reported, since refusing one can stop a whole test suite; refused only when the settings file
// says native_libraries: refuse.
class DeciderNativeLibrariesTest {

    private final RecordedCalls recorded = new RecordedCalls();

    @Test
    void reportsANativeLibraryUnlessTheSettingsFileSaysToRefuseIt(@TempDir final Path folder) throws IOException {
        final Path file = folder.resolve("airgap.yaml");
        Files.write(file, "native_libraries: refuse\n".getBytes(StandardCharsets.UTF_8));
        final Target library = Target.ofLibrary("sqlitejdbc");

        assertAll(
                () -> assertThat(recorded.decider("mode=refuse").decide(Kind.NATIVE_LIBRARY, library,
                        CallContext.NONE)).isNull(),
                () -> assertThat(recorded.decider("settings=" + file).decide(Kind.NATIVE_LIBRARY, library,
                        CallContext.NONE)).isInstanceOf(UnsatisfiedLinkError.class)
                        .hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(recorded.calls()).extracting(Call::getOutcome).containsExactly("reported", "refused"));
    }
}
