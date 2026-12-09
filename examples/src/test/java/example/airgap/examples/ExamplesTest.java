package example.airgap.examples;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each example old service, run end to end under the agent, reaches exactly what its approved report summary says: the
// systems, how each call ended, and which tests and lines of the service made them. Petclinic, kept with no schema, is
// started by the local-start loop, which infers the schema its approved copy says, replaying the behaviours it keeps,
// each answered as approved, with its Spring MVC routes kept; then on a real Postgres, made with that schema, where
// each behaviour answered otherwise than on H2 is an edge case, approved as such; and on airgap's stand-in driver,
// named in a property as a component written for testing names it, where each answers as approved. The Oracle
// application starts on H2 in Oracle mode, both when its settings name its database and when the loop must choose that
// stand-in itself and infer its schema; on an inferred schema, with made-up rows, its behaviours replay but needn't
// answer as approved. The ledger, which builds its database's address in code, is reached through the agent's
// redirect, and answers its approved behaviours. In every run the explorer sends only paths with each route's
// parameters filled.
class ExamplesTest {

    @TempDir
    Path folder;

    @Test
    void springWithGradleMatchesItsApprovedReport() throws IOException {
        final String made = ExampleRuns.gradle(ExampleRuns.copy("spring-orders", folder));
        assertThat(made).isEqualTo(ExampleRuns.approved("spring-orders", "gradle", made));
    }

    @Test
    void springWithMavenMatchesItsApprovedReport() throws IOException, InterruptedException {
        final String made = ExampleRuns.maven(ExampleRuns.copy("spring-orders", folder));
        assertThat(made).isEqualTo(ExampleRuns.approved("spring-orders", "maven", made));
    }

    @Test
    void plainJavaMatchesItsApprovedReport() throws IOException {
        final String made = ExampleRuns.gradle(ExampleRuns.copy("plain-billing", folder));
        assertThat(made).isEqualTo(ExampleRuns.approved("plain-billing", "gradle", made));
    }

    @Test
    void petclinicsSchemaAndChangelogAreInferredAsApprovedAndItAnswersItsApprovedBehaviours() throws IOException {
        final Path build = ExampleRuns.copy("petclinic", folder);
        final String made = LoopRuns.localStart(build, "petclinic-db");
        final String changelog = LoopRuns.changelog(build, "petclinic-db");
        final String replayed = LoopRuns.replayed(build);
        final String routes = LoopRuns.routes(build);
        LoopRuns.approveBehaviours(build, "petclinic");
        assertAll(
                () -> assertThat(LoopRuns.unfilledPaths(build)).isEmpty(),
                () -> assertThat(made).isEqualTo(ExampleRuns.approvedIn("petclinic", "petclinic-db.sql", made)),
                () -> assertThat(routes).contains("{\"framework\":\"spring-mvc\",\"method\":\"GET\","
                        + "\"path\":\"/owners/find\","),
                () -> assertThat(changelog).isEqualTo(ExampleRuns.approvedIn("petclinic",
                        "petclinic-db.changelog.sql", changelog)),
                () -> assertThat(replayed).startsWith("{\"replay\":").contains("\"differed\":[]"));
    }

    // A real Postgres needs shared memory, which an AI assistant's sandbox blocks
    @Test
    @Tag("no-sandbox")
    void petclinicOnARealPostgresMadeByItsApprovedChangelogAnswersItsBehavioursAsApproved() throws IOException {
        final Path build = LoopRuns.overlaid(ExampleRuns.copy("petclinic", folder), "petclinic", "on-postgres");
        LoopRuns.loop(build);
        final String replayed = LoopRuns.replayed(build);
        assertThat(replayed).isEqualTo(ExampleRuns.approvedIn("petclinic", "on-postgres-replay.json", replayed));
    }

    @Test
    void petclinicOnAirgapsStandInDriverAnswersItsApprovedBehaviours() throws IOException {
        final Path build = LoopRuns.overlaid(ExampleRuns.copy("petclinic", folder), "petclinic", "on-the-driver");
        LoopRuns.loop(build);
        assertThat(LoopRuns.replayed(build)).startsWith("{\"replay\":").contains("\"differed\":[]");
    }

    @Test
    void anOracleApplicationStartsOnH2InOracleModeAndAnswersItsApprovedBehaviours() throws IOException {
        final Path build = ExampleRuns.copy("oracle-hr", folder);
        LoopRuns.loop(build);
        final String replayed = LoopRuns.replayed(build);
        LoopRuns.approveBehaviours(build, "oracle-hr");
        assertAll(
                () -> assertThat(LoopRuns.unfilledPaths(build)).isEmpty(),
                () -> assertThat(replayed).startsWith("{\"replay\":").contains("\"differed\":[]"));
    }

    @Test
    void anApplicationThatBuildsItsDatabasesAddressInCodeIsRedirectedAndAnswersItsApprovedBehaviours()
            throws IOException {
        final Path build = ExampleRuns.copy("ledger", folder);
        LoopRuns.loop(build);
        final String replayed = LoopRuns.replayed(build);
        LoopRuns.approveBehaviours(build, "ledger");
        assertAll(
                () -> assertThat(LoopRuns.unfilledPaths(build)).isEmpty(),
                () -> assertThat(replayed).startsWith("{\"replay\":").contains("\"differed\":[]"));
    }

    @Test
    void anOracleDatabaseTheSettingsDontListIsChosenByLocalStartAndItsSchemaInferred() throws IOException {
        final Path build = ExampleRuns.copy("oracle-hr", folder);
        ExampleRuns.copy("oracle-hr/chosen", build);
        LoopRuns.loop(build);
        final String chosen = new String(Files.readAllBytes(build.resolve("testing/airgap-chosen-systems.json")),
                StandardCharsets.UTF_8);
        final String replayed = LoopRuns.replayed(build);
        assertAll(
                () -> assertThat(chosen).contains("\"approach\":\"h2-in-dialect\"", "\"schema\":\"infer\"",
                        "loop: oracle by its driver"),
                () -> assertThat(replayed).startsWith("{\"replay\":{\"replayed\":"));
    }

    @Test
    void petclinicsDatabaseIsChosenItsSchemaInferredAndAcceptedWithNoSettingsForIt() throws IOException {
        final Path build = ExampleRuns.copy("petclinic", folder);
        ExampleRuns.copy("petclinic/chosen", build);
        LoopRuns.loop(build);
        final Path accepted = build.resolve("testing/airgap-schemas/db-db.prd.example.invalid.sql");
        assertAll(
                () -> assertThat(new String(Files.readAllBytes(build.resolve("testing/airgap-chosen-systems.json")),
                        StandardCharsets.UTF_8)).contains("loop: postgresql by its driver"),
                () -> assertThat(new String(Files.readAllBytes(accepted), StandardCharsets.UTF_8))
                        .startsWith("-- accepted_by: loop").contains("CREATE TABLE owners"));
    }
}
