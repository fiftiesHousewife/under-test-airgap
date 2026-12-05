package example.airgap.examples;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// When local start finishes, with automatic set to apply, it writes the application's ForTesting, its stand-ins and
// the Playwright tests of its behaviours into src/test. Those tests then pass with the airgap plugin not applied, so
// no agent is attached: the class launches the application on airgap's stand-in driver, in Postgres's dialect for
// Petclinic, whose schema the loop inferred and accepted, and in Oracle's for the Oracle one, whose schema it keeps;
// and it says the run isn't guarded.
class ForTestingExamplesTest {

    @TempDir(cleanup = CleanupMode.ON_SUCCESS)
    Path folder;

    @ParameterizedTest
    @CsvSource({
        "petclinic, org.springframework.samples.petclinic.PetClinicApplication, postgresql:petclinic-db",
        "oracle-hr, example.hr.HrApplication, oracle:hr-db"})
    void theComponentForTestingAnswersItsBehavioursWithNoAgent(final String example, final String application,
            final String database) throws IOException {
        final String javaPackage = application.substring(0, application.lastIndexOf('.'));
        final Path build = ExampleRuns.copy(example, folder);
        ExampleRuns.copy(example + "/for-testing", build);
        LoopRuns.loop(build);
        ExampleRuns.run(build, "test", "-PwithoutAirgap");
        final String results = new String(Files.readAllBytes(build.resolve("build/test-results/test/TEST-"
                + javaPackage + ".ApplicationBehavioursTest.xml")), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(build.resolve("src/test/java/" + application.replace('.', '/') + "ForTesting.java"))
                        .isRegularFile(),
                () -> assertThat(build.resolve("src/test/resources/airgap-for-testing.properties")).content()
                        .contains("jdbc:airgap:" + database + ";schema=testing/airgap-schemas/"),
                () -> assertThat(results).containsPattern("tests=\"[1-9][0-9]*\"").contains("failures=\"0\"",
                        "errors=\"0\"", "this run isn't guarded"));
    }
}
