package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A server error is shown with the first exception the agent kept for its request, and its cause, or else with the
// stack trace the application logged during it: a trace logged before exploring began, or during an earlier request,
// isn't shown with it
class ExploredServerErrorsTest {

    @TempDir
    Path folder;

    private void logs(final String... lines) throws IOException {
        Files.write(folder.resolve(ExploredServerErrors.APPLICATION_LOG), (String.join("\n", lines) + "\n")
                .getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    @Test
    void showsTheTraceLoggedDuringTheRequestOnly() throws IOException {
        logs("java.lang.IllegalStateException: at startup", "\tat org.example.Start.run(Start.java:1)");
        final ExploredServerErrors errors = new ExploredServerErrors(folder.toFile());
        logs("java.lang.IllegalArgumentException: an earlier request", "\tat org.example.A.b(A.java:2)");
        errors.after("GET /clients", null, "");
        logs("java.lang.NumberFormatException: For input string: \"x\"", "\tat org.example.Loans.of(Loans.java:3)");
        errors.after("POST /loans", "with every field at its best value", "");
        assertThat(errors.shown()).containsExactly("POST /loans: with every field at its best value; the application"
                + " logged java.lang.NumberFormatException: For input string: \"x\""
                + " at org.example.Loans.of(Loans.java:3)");
    }

    @Test
    void showsWhyAloneWhenTheApplicationHasNoLog() throws IOException {
        final ExploredServerErrors errors = new ExploredServerErrors(new File(folder.toFile(), "none"));
        errors.after("POST /loans", "why", "");
        assertThat(errors.shown()).containsExactly("POST /loans: why");
    }

    @Test
    void showsTheExceptionTheAgentKeptForTheRequestOverWhatWasLogged() throws IOException {
        final ExploredServerErrors errors = new ExploredServerErrors(folder.toFile());
        logs("java.lang.NumberFormatException: logged", "\tat org.example.Loans.of(Loans.java:3)");
        errors.after("POST /loans", "why", "java.lang.IllegalStateException: no row at A.b:2 (a missing row)");
        assertThat(errors.shown()).containsExactly("POST /loans: why; it threw java.lang.IllegalStateException: no row"
                + " at A.b:2 (a missing row)");
    }
}
