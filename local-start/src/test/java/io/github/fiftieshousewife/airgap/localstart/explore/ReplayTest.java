package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The behaviours an exploration kept, once approved, are sent again in order by the next start, which answers each as
// approved; one approved otherwise is named with how it differed. The login's password is never written.
class ReplayTest {

    // Explores, approves what it kept, changed as given, and replays it; the explore log's last line
    private static String replayed(final Path folder, final String from, final String to)
            throws IOException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        SmallApplication.explore(folder, record, null);
        final File approved = folder.resolve("approved.json").toFile();
        final String kept = new String(Files.readAllBytes(folder.resolve(Behaviours.FILE)), StandardCharsets.UTF_8);
        Files.write(approved.toPath(), kept.replace(from, to).getBytes(StandardCharsets.UTF_8));
        SmallApplication.explore(folder, record, approved);
        final List<String> log = Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8);
        return log.get(log.size() - 1);
    }

    @Test
    void answersEachAsApproved(@TempDir final Path folder) throws IOException, InterruptedException {
        final String line = replayed(folder, "", "");
        final String kept = new String(Files.readAllBytes(folder.resolve(Behaviours.FILE)), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(line).startsWith("{\"replay\":{").contains("\"differed\":[]"),
                () -> assertThat(kept).contains("\"given\":[\"username\",\"password\"]", "item.action-found")
                        .doesNotContain("secret"));
    }

    @Test
    void namesOneApprovedOtherwise(@TempDir final Path folder) throws IOException, InterruptedException {
        final String line = replayed(folder, "\"statements\":[\"item.action-found\"]", "\"statements\":[]");
        assertThat(line).contains("\"as_approved\":", "GET /item.action", "sent [item.action-found], approved []");
    }
}
