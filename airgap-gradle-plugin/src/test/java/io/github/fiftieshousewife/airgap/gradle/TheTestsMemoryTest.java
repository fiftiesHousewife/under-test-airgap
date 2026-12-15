package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.file.Path;
import java.util.Arrays;
import org.gradle.api.Project;
import org.gradle.api.tasks.testing.Test;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.io.TempDir;

// characterizationTest takes the project's test task's heap and JVM arguments, but not where the build gave it its own,
// nor the agent's argument; and the airgap settings file the loop read, so its tests may read the values the explorer
// had.
class TheTestsMemoryTest {

    @TempDir
    Path folder;

    @org.junit.jupiter.api.Test
    void takesTheProjectsTestHeapAndArgumentsButNotWhereItHasItsOwn() {
        final Project project = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        project.getPluginManager().apply("java");
        project.getPluginManager().apply(AirgapPlugin.class);
        final Test own = (Test) project.getTasks().getByName("test");
        own.setMaxHeapSize("2g");
        own.setMinHeapSize("256m");
        own.jvmArgs(Arrays.asList("-XX:MaxMetaspaceSize=1g", "-javaagent:other.jar"));
        final Test airgap = (Test) project.getTasks().getByName(CharacterizationTests.TEST_TASK);
        airgap.setMinHeapSize("1g");
        AsTheProjectsTests.copyMemory(own, airgap);
        assertAll(
                () -> assertThat(airgap.getMaxHeapSize()).isEqualTo("2g"),
                () -> assertThat(airgap.getMinHeapSize()).isEqualTo("1g"),
                () -> assertThat(airgap.getJvmArgs()).contains("-XX:MaxMetaspaceSize=1g")
                        .doesNotContain("-javaagent:other.jar"),
                () -> assertThat(CharacterizationTests.allowed(project, airgap,
                        project.getObjects().listProperty(String.class))
                        .get()).containsExactly("file:airgap-local-start.json"));
    }
}
