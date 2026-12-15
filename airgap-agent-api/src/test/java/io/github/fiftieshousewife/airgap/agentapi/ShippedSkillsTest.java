package io.github.fiftieshousewife.airgap.agentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each shipped skill is written into both assistants' folders with a marker; a later run replaces only what is still as
// airgap wrote it, leaves a skill a person changed with the newer one beside the build's output, leaves a folder airgap
// didn't write, and writes nothing when the settings turn it off.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own temporary folder")
class ShippedSkillsTest {

    private static final String SKILL = ".claude/skills/adopt-airgap/";
    private static final String GITHUB = ".github/skills/adopt-airgap/";

    @TempDir
    File root;

    private List<String> written() throws IOException {
        return ShippedSkills.written(root, new File(root, "build/airgap/skills"));
    }

    private String read(final String path) throws IOException {
        return new String(Files.readAllBytes(new File(root, path).toPath()), StandardCharsets.UTF_8);
    }

    private void write(final String path, final String text) throws IOException {
        final File file = new File(root, path);
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void writesEachSkillIntoBothFoldersThenNothingWhileItIsCurrent() throws IOException {
        final List<String> first = written();
        assertAll(
                () -> assertThat(first).hasSize(8).allMatch(row -> row.startsWith("[+] wrote the ")),
                () -> assertThat(read(SKILL + "SKILL.md")).startsWith("---\nname: adopt-airgap"),
                () -> assertThat(read(".github/skills/triage-airgap-refusals/SKILL.md")).contains("triage"),
                () -> assertThat(read(SKILL + ShippedSkills.MARKER)).startsWith("version ").contains("\nSKILL.md "),
                () -> assertThat(written()).isEmpty());
    }

    @Test
    void replacesAnUnchangedSkillAndLeavesAChangedOne() throws IOException, NoSuchAlgorithmException {
        written();
        final String older = "version 0.9\nSKILL.md " + sha256("an older skill\n") + "\n";
        write(SKILL + "SKILL.md", "an older skill\n");
        write(SKILL + ShippedSkills.MARKER, older);
        write(GITHUB + "SKILL.md", "a person's edit\n");
        write(GITHUB + ShippedSkills.MARKER, older);
        final List<String> rows = written();
        assertAll(
                () -> assertThat(rows).hasSize(2),
                () -> assertThat(rows.get(0)).startsWith("[+] updated the adopt-airgap skill in "),
                () -> assertThat(rows.get(1)).startsWith("[!] the adopt-airgap skill in ").contains("was changed"),
                () -> assertThat(read(SKILL + "SKILL.md")).startsWith("---\nname: adopt-airgap"),
                () -> assertThat(read(GITHUB + "SKILL.md")).isEqualTo("a person's edit\n"),
                () -> assertThat(new File(root, "build/airgap/skills/" + GITHUB + "SKILL.md")).isFile());
    }

    private static String sha256(final String text) throws NoSuchAlgorithmException {
        final StringBuilder hex = new StringBuilder();
        for (final byte each : MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) {
            hex.append(String.format(Locale.ROOT, "%02x", each));
        }
        return hex.toString();
    }

    @Test
    void leavesAFolderAirgapDidNotWriteAndWritesNothingWhenTurnedOff() throws IOException {
        write(SKILL + "SKILL.md", "installed by APM\n");
        final List<String> rows = written();
        final File other = new File(root, "other");
        write("other/testing/airgap.yaml", "mode: refuse\nskills: false # vetted first\n");
        assertAll(
                () -> assertThat(rows).hasSize(7).noneMatch(row -> row.contains(SKILL)),
                () -> assertThat(read(SKILL + "SKILL.md")).isEqualTo("installed by APM\n"),
                () -> assertThat(ShippedSkills.written(other, new File(other, "build"))).isEmpty());
    }
}
