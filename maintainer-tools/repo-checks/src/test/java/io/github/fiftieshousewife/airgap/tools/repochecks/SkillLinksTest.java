package io.github.fiftieshousewife.airgap.tools.repochecks;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkillLinksTest {

    @TempDir
    Path root;

    @Test
    void reportsEachSkillWithNoLinkForClaudeCode() throws IOException {
        skill("linked");
        skill("new-skill");
        Files.createDirectories(root.resolve(".claude/skills"));
        Files.createSymbolicLink(root.resolve(".claude/skills/linked"), Path.of("../../.github/skills/linked"));

        assertThat(new SkillLinks().check(root)).singleElement().extracting(Problem::message)
                .isEqualTo("has no link to the skill new-skill; add it with ln -s ../../.github/skills/new-skill"
                        + " new-skill");
    }

    @Test
    void passesWithNoLinksFolder() throws IOException {
        skill("any");

        assertThat(new SkillLinks().check(root)).isEmpty();
    }

    private void skill(final String name) throws IOException {
        final Path folder = Files.createDirectories(root.resolve(".github/skills").resolve(name));
        Files.writeString(folder.resolve("SKILL.md"), "---\nname: " + name + "\n---\n");
    }
}
