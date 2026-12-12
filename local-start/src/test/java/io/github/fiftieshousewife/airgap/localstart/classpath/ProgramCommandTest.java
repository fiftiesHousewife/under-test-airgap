package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// One of the loop's programs run as the start runs the application: the same java and options, the agent's report
// its own, the application's class path with the loop's code after it
class ProgramCommandTest {

    private static final List<String> START = Arrays.asList("/jdk/bin/java", "-Xmx1g",
            "-javaagent:agent.jar=report=/b/calls.jsonl;run=local-start", "-javaagent:other.jar=report=keep",
            "-cp", "app.jar" + File.pathSeparator + "lib.jar", "com.example.Main", "--port=8080");

    @Test
    void runsTheProgramAsTheStartRunsTheApplicationWithAReportOfItsOwn() {
        final List<String> command = ProgramCommand.of(START, new File("r", "calls.jsonl"), "a.Program");

        assertAll(
                () -> assertThat(command.subList(0, 2)).containsExactly("/jdk/bin/java", "-Xmx1g"),
                () -> assertThat(command.get(2)).isEqualTo("-javaagent:agent.jar=report="
                        + new File("r", "calls.jsonl").getAbsolutePath() + ";run=local-start"),
                () -> assertThat(command.get(4)).isEqualTo("-cp"),
                () -> assertThat(command.get(5)).startsWith("app.jar" + File.pathSeparator + "lib.jar"
                        + File.pathSeparator).endsWith(OwnCode.classPath()),
                () -> assertThat(command.get(6)).isEqualTo("a.Program"),
                () -> assertThat(command).hasSize(7));
    }

    @Test
    void changesTheReportOfEveryAgentNamedOnTheStart() {
        assertThat(ProgramCommand.of(START, new File("r", "x.jsonl"), "a.Program").get(3))
                .isEqualTo("-javaagent:other.jar=report=" + new File("r", "x.jsonl").getAbsolutePath());
    }

    @Test
    void readsTheClassPathAfterClasspathAsAfterCp() {
        assertThat(ProgramCommand.classPath(Arrays.asList("java", "-classpath", "a.jar" + File.pathSeparator
                + File.pathSeparator + "classes", "Main"))).containsExactly(new File("a.jar"), new File("classes"));
    }

    @Test
    void runsNothingForAStartThatNamesNoClassPath() {
        assertAll(
                () -> assertThat(ProgramCommand.of(Arrays.asList("java", "-jar", "app.jar"), new File("r"), "a.P"))
                        .isEmpty(),
                () -> assertThat(ProgramCommand.of(Arrays.asList("java", "-cp"), new File("r"), "a.P")).isEmpty(),
                () -> assertThat(ProgramCommand.classPath(Arrays.asList("java", "-cp"))).isEmpty());
    }
}
