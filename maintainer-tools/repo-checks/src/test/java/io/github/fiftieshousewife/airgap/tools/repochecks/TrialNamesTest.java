package io.github.fiftieshousewife.airgap.tools.repochecks;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrialNamesTest {

    @TempDir
    Path root;

    private void write(final String path, final String text) throws IOException {
        final Path file = root.resolve(path);
        Files.createDirectories(Objects.requireNonNull(file.getParent(), "the file's folder"));
        Files.writeString(file, text);
    }

    @Test
    void namesEachSourceThatNamesATriedApplicationButNotTheBacklogOrTheList() throws IOException {
        write(TrialNames.LIST, "# tried\nAcme-Ledger\n");
        write("module/src/main/java/Found.java", "// as acme-ledger writes its dates\n");
        write("module/src/main/java/Clean.java", "// as an application writes its dates\n");
        write("plan/backlog.yaml", "notes: tried on Acme-Ledger\n");

        assertThat(new TrialNames().check(new RepoFiles(root))).extracting(problem -> root.relativize(problem.file())
                .toString()).containsExactly("module/src/main/java/Found.java");
    }

    @Test
    void leavesOutTheFoldersAnApplicationsLineExcepts() throws IOException {
        write(TrialNames.LIST, "Acme-Ledger except corpora/ legacy/\n");
        write("corpora/src/main/java/Corpus.java", "// the Acme-Ledger corpus\n");
        write("legacy/src/test/java/Old.java", "// Acme-Ledger\n");
        write("airgap-test-bench/api-explorer/src/main/java/Rules.java", "// as Acme-Ledger names a field\n");

        assertThat(new TrialNames().check(new RepoFiles(root))).extracting(problem -> root.relativize(problem.file())
                .toString()).containsExactly("airgap-test-bench/api-explorer/src/main/java/Rules.java");
    }
}
