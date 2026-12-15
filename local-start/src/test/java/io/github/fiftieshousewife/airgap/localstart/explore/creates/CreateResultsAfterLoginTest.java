package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A create run again after a login, its first end replaced by how it ends then
class CreateResultsAfterLoginTest {

    private final List<String> rows = new ArrayList<>();
    private final Progress console = new Progress() {
        @Override
        public void row(final String text) {
            rows.add(text.trim().split(" ")[0]);
        }
    };

    // A create run again after a login ends as it ends then, its tries counted on, and the login is shown
    @Test
    void takesTheEndOfACreateRunAgainAfterALogin(@TempDir final Path folder) throws IOException {
        final CreateResults results = new CreateResults();
        results.tried("POST /api/loans");
        results.ended(Collections.singletonMap("POST /api/loans", Next.stopped("Denied")), console);
        results.again(console).accept(List.of("POST /api/loans"));
        results.tried("POST /api/loans");
        results.ended(Collections.singletonMap("POST /api/loans", Next.made("loans")), console);
        results.write(folder.toFile());
        final List<String> written = Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8);
        assertAll(() -> assertThat(rows).containsExactly("failed", "pass", "succeeded"), () -> assertThat(written)
                .containsExactly(
                        "{\"create\":\"POST /api/loans\",\"ended\":\"succeeded\",\"requests\":2,\"table\":\"loans\"}"));
    }

    // A create blocked before the login, its end not yet shown, and made after it, stays made when the first run's
    // blocked ends come last
    @Test
    void keepsACreateMadeAfterALoginThoughItsEarlierBlockComesLast() {
        final CreateResults results = new CreateResults();
        results.again(console).accept(List.of("POST /api/loans/{id}/fees"));
        results.ended(Collections.singletonMap("POST /api/loans/{id}/fees", Next.made("fees")), console);
        results.ended(Collections.singletonMap("POST /api/loans/{id}/fees", Next.blocked("POST /api/loans")), console);
        assertThat(rows).containsExactly("pass", "succeeded");
    }
}
