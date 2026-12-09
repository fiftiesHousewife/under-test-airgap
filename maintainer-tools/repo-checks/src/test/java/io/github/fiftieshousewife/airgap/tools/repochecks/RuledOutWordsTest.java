package io.github.fiftieshousewife.airgap.tools.repochecks;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RuledOutWordsTest {

    @TempDir
    Path root;

    @Test
    void namesRefusedNeverAndAnswerAboutHttpInProseButNotCodeOrLinks() throws IOException {
        final Path guide = root.resolve("docs/guides/a-guide.md");
        Files.createDirectories(Objects.requireNonNull(guide.getParent(), "the guide's folder"));
        Files.writeString(guide, "A call is refused.\n\nThe server answers each request.\n\n"
                + "Use `keep-refused` and [triage](../triage-airgap-refusals.md).\n\n"
                + "A stub answers a procedure's call.\n\nIt never starts.\n\n"
                + "List them in `never` or [Never with made-up success](../decisions.md).\n");

        assertThat(new RuledOutWords().check(new RepoFiles(root))).extracting(Problem::message).containsExactly(
                "\"refused\" where the agent blocks: say blocked",
                "\"answer\" about HTTP: say responds or response, in: the server answers each request.",
                "\"never\": say doesn't, isn't or what does happen, in: it never starts.");
    }
}
