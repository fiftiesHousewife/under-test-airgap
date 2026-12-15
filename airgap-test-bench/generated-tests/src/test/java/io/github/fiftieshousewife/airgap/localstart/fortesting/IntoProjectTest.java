package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A file goes where it belongs unless the project has a different one there, when it goes beside it as .proposed.
// Many files' rows are summed in one, but a file kept as the project's own keeps its row.
class IntoProjectTest {

    @Test
    void writesBesideAProjectsOwnFileAndNeverOverIt(@TempDir final Path folder) throws IOException {
        final File file = new File(folder.toFile(), "src/test/A.java");
        final String first = IntoProject.write(file, "one");
        final String same = IntoProject.write(file, "one");
        final String different = IntoProject.write(file, "two");
        final File proposed = new File(file.getParentFile(), "A.java.proposed");
        assertAll(
                () -> assertThat(first).isEqualTo("[+] a file: A.java"),
                () -> assertThat(same).startsWith("[=]"),
                () -> assertThat(different).startsWith("[-]").endsWith("A.java.proposed"),
                () -> assertThat(TextFiles.read(file)).isEqualTo("one"),
                () -> assertThat(TextFiles.read(proposed)).isEqualTo("two"));
    }

    @Test
    void sumsManyFilesRowsInOneButKeepsEachTheProjectHolds() {
        assertThat(IntoProject.summed(Arrays.asList("[+] a file: A.java", "[+] a file: B.java", "[=] a file: C.java,"
                + " already as written", "[-] a file: D.java is the project's own, so airgap's is beside it,"
                + " D.java.proposed"), "tests", new File("tests"))).containsExactly(
                "[+] tests: 3 files in tests, 1 already as written",
                "[-] a file: D.java is the project's own, so airgap's is beside it, D.java.proposed");
    }
}
