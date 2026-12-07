package io.github.fiftieshousewife.airgap.maven;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.apache.maven.MavenExecutionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Once Maven has read the projects, the extension writes the AI assistant skills airgap ships into the build's root.
class AirgapLifecycleTest {

    @Test
    void writesTheShippedSkillsIntoTheBuildsRoot(@TempDir final Path root) throws MavenExecutionException {
        AirgapLifecycle.writeSkills(root.toFile());
        assertThat(root.resolve(".github/skills/triage-airgap-refusals/SKILL.md")).isRegularFile();
    }
}
