package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SeparateJvmMethodRunsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("A recipe run in a JVM of its own gives the value the method returned, or the exception it threw")
    void runsRecipesInAJvmOfItsOwn() {
        try (SeparateJvmMethodRuns runs = new SeparateJvmMethodRuns(command(MethodRunsProgram.class.getName()),
                folder.resolve("method-runs.log").toFile())) {
            assertThat(Arrays.asList(runs.run(parsed("12")), runs.run(parsed("twelve")))).containsExactly(
                    Collections.singletonMap("value", 12.0),
                    Collections.singletonMap("threw", NumberFormatException.class.getName()));
        }
    }

    @Test
    @DisplayName("A JVM that can't start runs nothing, and every recipe is undecided")
    void runsNothingWhenTheJvmCantStart() {
        try (SeparateJvmMethodRuns runs = new SeparateJvmMethodRuns(command("a.Missing"),
                folder.resolve("method-runs.log").toFile())) {
            assertThat(runs.run(parsed("12"))).isEmpty();
        }
    }

    private static List<String> command(final String program) {
        return Arrays.asList(new File(System.getProperty("java.home"), "bin/java").getAbsolutePath(), "-cp",
                System.getProperty("java.class.path"), program);
    }

    private static Map<String, Object> parsed(final String text) {
        final Map<String, Object> recipe = new LinkedHashMap<>();
        recipe.put("call", "parseInt");
        recipe.put("owner", "java/lang/Integer");
        recipe.put("descriptor", "(Ljava/lang/String;)I");
        recipe.put("static", true);
        recipe.put("arguments", Collections.singletonList(Collections.singletonMap("value", text)));
        return recipe;
    }
}
