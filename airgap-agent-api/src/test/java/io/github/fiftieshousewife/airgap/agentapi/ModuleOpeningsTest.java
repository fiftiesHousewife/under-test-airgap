package io.github.fiftieshousewife.airgap.agentapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModuleOpeningsTest {

    private static final String GRADLE_JVMARGS = "-Xmx12g"
            + " --add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED"
            + " --add-opens=java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED"
            + " --add-opens=java.rmi/sun.rmi.transport=null --add-opens=java.base/java.lang=ALL-UNNAMED";
    private static final List<String> OPENINGS = Arrays.asList("--add-opens=java.base/java.lang=ALL-UNNAMED");

    @TempDir
    Path jdks;

    @Test
    void readsEachOpeningToTheApplicationsClassesOnceWrittenWithAnEqualsSign() {
        assertThat(ModuleOpenings.declared(GRADLE_JVMARGS)).containsExactly(
                "--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
                "--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED");
    }

    @Test
    void addsTheOpeningsAfterTheJavaProgramOfAJdkWithModules() throws IOException {
        final String java = jdk("21", "21.0.1");

        assertThat(ModuleOpenings.added(Arrays.asList(java, "-Xmx1g", "-cp", "app.jar", "Main"), OPENINGS))
                .containsExactly(java, OPENINGS.get(0), "-Xmx1g", "-cp", "app.jar", "Main");
    }

    @Test
    void leavesTheStartOfAJdk8AsItIs() throws IOException {
        final List<String> command = Arrays.asList(jdk("8", "1.8.0_512"), "-cp", "app.jar", "Main");

        assertThat(ModuleOpenings.added(command, OPENINGS)).isEqualTo(command);
    }

    private String jdk(final String name, final String version) throws IOException {
        final Path home = jdks.resolve(name);
        Files.createDirectories(home.resolve("bin"));
        Files.write(home.resolve("release"), ("JAVA_VERSION=\"" + version + "\"\n").getBytes(StandardCharsets.UTF_8));
        return home.resolve("bin").resolve("java").toString();
    }
}
