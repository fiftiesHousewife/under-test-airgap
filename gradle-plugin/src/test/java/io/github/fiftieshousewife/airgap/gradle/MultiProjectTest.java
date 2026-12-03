package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.shared.SettingsFiles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.tasks.testing.Test;
import org.gradle.process.CommandLineArgumentProvider;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

// In a build of several projects, the plugin applied to the root guards every project, each project starts from the
// root's settings, and finds the build's settings file unless it has its own.
class MultiProjectTest {

    @TempDir
    Path folder;

    private Project root;
    private Project orders;

    @BeforeEach
    void applyThePluginToTheRoot() throws IOException {
        root = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        final File ordersFolder = Files.createDirectories(folder.resolve("services").resolve("orders")).toFile();
        orders = ProjectBuilder.builder().withName("orders").withParent(root).withProjectDir(ordersFolder).build();
        orders.getPluginManager().apply("java");
        root.getPluginManager().apply(AirgapPlugin.class);
        final File jar = Files.createFile(folder.resolve("airgap-agent.jar")).toFile();
        orders.getConfigurations().getByName(AirgapPlugin.AGENT_CONFIGURATION).getDependencies().clear();
        orders.getDependencies().add(AirgapPlugin.AGENT_CONFIGURATION, orders.files(jar));
    }

    private static Path settingsIn(final Path project) throws IOException {
        final Path file = Files.createDirectories(project.resolve("testing")).resolve("airgap.yaml");
        return Files.write(file, "mode: report\n".getBytes(StandardCharsets.UTF_8));
    }

    private String ordersTestArguments() {
        final List<String> arguments = new ArrayList<>();
        for (final CommandLineArgumentProvider provider
                : ((Test) orders.getTasks().getByName("test")).getJvmArgumentProviders()) {
            provider.asArguments().forEach(arguments::add);
        }
        return String.join(" ", arguments);
    }

    @org.junit.jupiter.api.Test
    void guardsEveryProjectWithTheRootsSettingsAndSettingsFile() throws IOException {
        final Path rootFile = settingsIn(folder);
        final AirgapExtension rootSettings = root.getExtensions().getByType(AirgapExtension.class);
        rootSettings.getMode().set("log");
        rootSettings.getAllow().add("tibrv:7522");

        assertAll(
                () -> assertThat(orders.getPlugins().hasPlugin(AirgapPlugin.class)).isTrue(),
                () -> assertThat(ordersTestArguments()).contains(";settings=" + rootFile.toFile().getCanonicalPath()
                        + ";mode=log;run=test;allow=tibrv:7522"));
    }

    @org.junit.jupiter.api.Test
    void aProjectsOwnSettingsFileAndBlockWin() throws IOException {
        settingsIn(folder);
        final Path ownFile = settingsIn(orders.getProjectDir().toPath());
        root.getExtensions().getByType(AirgapExtension.class).getMode().set("log");
        orders.getExtensions().getByType(AirgapExtension.class).getMode().set("refuse");

        assertThat(ordersTestArguments())
                .contains(";settings=" + ownFile.toFile().getCanonicalPath() + ";mode=refuse;run=test");
    }

    @org.junit.jupiter.api.Test
    void looksForTheSettingsFileInEachFolderUpToTheRootNearestFirst() throws IOException {
        final File top = root.getRootDir();
        assertThat(SettingsFiles.candidates(orders.getProjectDir(), orders.getRootDir())).containsExactly(
                new File(top, "services/orders/testing/airgap.yaml"), new File(top, "services/testing/airgap.yaml"),
                new File(top, "testing/airgap.yaml"));
    }
}
