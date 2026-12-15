package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// One of the loop's programs run as the start runs the application: the same java and options, airgap's agent with
// a report of its own and no other agent, the application's class path with the loop's code after it
class ProgramCommandTest {

    private static final List<String> START = Arrays.asList("/jdk/bin/java", "-Xmx1g",
            "-javaagent:agent.jar=report=/b/calls.jsonl;run=local-start", "-javaagent:jacoco.jar=destfile=jacoco.exec",
            "-cp", "app.jar" + File.pathSeparator + "lib.jar", "com.example.Main", "--port=8080");

    @Test
    void runsTheProgramAsTheStartRunsTheApplicationWithAReportOfItsOwn() {
        final List<String> command = ProgramCommand.of(START, new File("r", "calls.jsonl"), "a.Program");

        assertAll(
                () -> assertThat(command.subList(0, 2)).containsExactly("/jdk/bin/java", "-Xmx1g"),
                () -> assertThat(command.get(2)).isEqualTo("-javaagent:agent.jar=report="
                        + new File("r", "calls.jsonl").getAbsolutePath() + ";run=local-start"),
                () -> assertThat(command.get(3)).isEqualTo("-cp"),
                () -> assertThat(command.get(4)).startsWith("app.jar" + File.pathSeparator + "lib.jar"
                        + File.pathSeparator).endsWith(OwnCode.classPath()),
                () -> assertThat(command.get(5)).isEqualTo("a.Program"),
                () -> assertThat(command).hasSize(6));
    }

    // Another tool's agent, such as JaCoCo's, would write into the application's own files as the program ended
    @Test
    void leavesOutEveryOtherToolsAgent() {
        assertThat(ProgramCommand.of(START, new File("r", "x.jsonl"), "a.Program"))
                .noneMatch(part -> part.contains("jacoco"));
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
