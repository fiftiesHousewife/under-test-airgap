package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.testing.Test;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.io.TempDir;

// The baseline in builds and files that aren't the usual: the plugin applied only to a subproject, an entry an editor
// respaced or reordered, a file that isn't JSON, and a baseline that changes after a run that passed.
class BaselineEdgesTest {

    private static final String KNOWN = "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"}";

    @TempDir
    Path folder;

    private static void write(final Path file, final String text) throws IOException {
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    @org.junit.jupiter.api.Test
    void aSubprojectAppliedAloneKeepsItsOwnBaselineTask() {
        final Project root = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        final Project app = ProjectBuilder.builder().withName("app").withParent(root).build();
        app.getExtensions().getExtraProperties().set("airgap.baseline", "update");
        app.getPluginManager().apply("java");
        app.getPluginManager().apply(AirgapPlugin.class);
        final Test test = (Test) app.getTasks().getByName("test");

        assertThat(test.getFinalizedBy().getDependencies(test)).extracting(Task::getPath)
                .contains(":app:" + AirgapPlugin.BASELINE_TASK);
    }

    @org.junit.jupiter.api.Test
    void readsAnEntryHoweverItIsSpacedOrOrderedAndRefusesAFileThatIsntJson() throws IOException {
        final Path respaced = folder.resolve("respaced.json");
        write(respaced, "{ \"baseline\": [\n  { \"target\": \"db.example.invalid:5432\", \"kind\": \"tcp\" }\n] }\n");
        final Path broken = folder.resolve("broken.json");
        write(broken, "{\"baseline\":[\n{\"kind\":\"tcp\",\n");

        assertAll(
                () -> assertThat(BaselineFile.entries(respaced.toFile())).containsExactly(KNOWN),
                () -> assertThatThrownBy(() -> BaselineFile.entries(broken.toFile())).isInstanceOf(IOException.class)
                        .hasMessageContaining("isn't a baseline the update can read"));
    }

    @org.junit.jupiter.api.Test
    void eachBaselineTheAgentMayReadIsAnInputOfTheRun() throws IOException {
        final Project orders = ProjectBuilder.builder().withName("orders").withProjectDir(folder.toFile()).build();
        orders.getPlugins().apply(JavaPlugin.class);
        orders.getPlugins().apply(AirgapPlugin.class);
        final Test test = orders.getTasks().withType(Test.class).getByName("test");

        assertThat(test.getJvmArgumentProviders()).filteredOn(AgentArguments.class::isInstance)
                .flatExtracting(provider -> ((AgentArguments) provider).getBaselineFiles())
                .contains(new File(folder.toFile().getAbsoluteFile(), BaselineFile.COMMITTED).getCanonicalFile());
    }
}
