package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Runs recipes in a JVM of its own, on the application's class path under the agent (see
 * {@link SeparateJvmMethodRuns}): each line read is a recipe, and each answer is written as one line that starts
 * with {@link #ANSWER}, as the application may write lines of its own.
 */
public final class MethodRunsProgram {

    public static final String ANSWER = "airgap-method-run ";

    private MethodRunsProgram() {
    }

    /**
     * @param arguments none
     * @throws IOException if the recipes can't be read or the answers written
     */
    public static void main(final String... arguments) throws IOException {
        final InProcessMethodRuns runs = new InProcessMethodRuns(MethodRunsProgram.class.getClassLoader());
        try (BufferedReader recipes = new BufferedReader(new InputStreamReader(
                new FileInputStream(FileDescriptor.in), StandardCharsets.UTF_8));
                PrintWriter answers = new PrintWriter(new OutputStreamWriter(
                        new FileOutputStream(FileDescriptor.out), StandardCharsets.UTF_8))) {
            for (String line = recipes.readLine(); line != null; line = recipes.readLine()) {
                answers.println(ANSWER + JsonWriting.of(runs.run(recipeIn(line))));
                answers.flush();
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> recipeIn(final String line) {
        return (Map<String, Object>) JsonText.parse(line);
    }
}
