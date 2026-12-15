package example.airgap.examples;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// When the test bench finishes, it generates the application's ForTesting, its stand-ins and the tests of its
// behaviours into build/generated/airgap/characterization-tests, which the airgap plugin compiles and runs as its own
// source set, characterizationTests. They pass through characterizationTest, under the agent: the class launches the
// application on airgap's stand-in driver, in Postgres's dialect for Petclinic, whose schema the loop inferred and
// accepted, and in Oracle's for the Oracle one, whose schema it keeps; and the agent refuses nothing. Once adopted into
// src/characterization-tests they pass from there, and the test bench no longer generates them; its next run moves what
// the project keeps under testing/ into their fixtures and reads it from there, and they still pass.
class ForTestingExamplesTest {

    @TempDir(cleanup = CleanupMode.ON_SUCCESS)
    Path folder;

    @ParameterizedTest
    @CsvSource({
        "petclinic, org.springframework.samples.petclinic.PetClinicApplication, postgresql:petclinic-db",
        "oracle-hr, example.hr.HrApplication, oracle:hr-db",
        "ledger, example.ledger.LedgerApplication, postgresql:ledger-db"})
    void theComponentForTestingAnswersItsBehavioursThroughThePluginsTask(final String example,
            final String application, final String database) throws IOException {
        final String system = database.substring(database.indexOf(':') + 1);
        final Path build = ExampleRuns.copy(example, folder);
        ExampleRuns.copy(example + "/for-testing", build);
        final List<String> runs = generatedAdoptedThenLoopedAgain(build, application);
        assertAll(
                () -> assertThat(build.resolve("build/generated/airgap/characterization-tests/resources")
                        .resolve("airgap-for-testing.properties"))
                        .doesNotExist(),
                () -> assertThat(adopted(build, "java/" + application.replace('.', '/') + "ForTesting.java")).exists(),
                () -> assertThat(adopted(build, "resources/airgap-for-testing.properties")).content()
                        .contains("airgap.changelog." + system + "=jdbc:airgap:" + database).doesNotContain(";schema="),
                () -> assertThat(adopted(build, "resources/airgap/" + system + "/changelog.sql")).content()
                        .contains("-- changeset "),
                () -> assertThat(runs).hasSize(3).allSatisfy(ForTestingExamplesTest::passed),
                () -> assertThat(build.resolve("testing"))
                        .isDirectoryNotContaining("glob:**/airgap-{schemas,procedures}"),
                () -> assertThat(refusals(build.resolve("build/airgap/characterizationTest/calls.jsonl"))).isEmpty());
    }

    private static Path adopted(final Path build, final String path) {
        return build.resolve("src/characterization-tests/" + path);
    }

    // The tests' results as generated, once adopted, and once the loop has run again on the adopted fixtures
    private static List<String> generatedAdoptedThenLoopedAgain(final Path build, final String application)
            throws IOException {
        final List<String> runs = new ArrayList<>();
        LoopRuns.loop(build);
        ExampleRuns.run(build, "characterizationTest");
        runs.add(results(build, application));
        ExampleRuns.run(build, "airgapAdoptCharacterizationTests");
        ExampleRuns.run(build, "clean", "characterizationTest");
        runs.add(results(build, application));
        LoopRuns.loop(build);
        ExampleRuns.run(build, "clean", "characterizationTest");
        runs.add(results(build, application));
        return runs;
    }

    private static void passed(final String results) {
        assertThat(results).containsPattern("tests=\"[1-9][0-9]*\"").doesNotContainPattern("(failures|errors)=\"[1-9]");
    }

    // The agent's report lines of refused calls; it writes no report when nothing was reported
    private static String refusals(final Path report) {
        return Files.isRegularFile(report) && read(report).contains("\"refused\"") ? read(report) : "";
    }

    // Every behaviours class's results, one after another
    private static String results(final Path build, final String application) throws IOException {
        final String behaviours = "TEST-" + application.substring(0, application.lastIndexOf('.')) + ".behaviours.";
        try (Stream<Path> files = Files.list(build.resolve("build/test-results/characterizationTest"))) {
            return files
                    .filter(file -> String.valueOf(file.getFileName()).startsWith(behaviours))
                    .map(ForTestingExamplesTest::read).collect(Collectors.joining("\n"));
        }
    }

    private static String read(final Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
