package io.github.fiftieshousewife.airgap.testbench.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The settings' defaults are the schema's; a key nobody reads, a value of the wrong type or a system that isn't an
// object stops the loop naming it, rather than being quietly replaced by a default.
class TestBenchSettingsTest {

    private static final File ROOT = new File(".");

    @Test
    void takesTheSchemasDefaults() throws IOException {
        final TestBenchSettings settings = TestBenchSettings.parse("{}", ROOT);

        assertAll(
                () -> assertThat(settings.getTimeLimitSeconds()).isEqualTo(180),
                () -> assertThat(settings.getSettleSeconds()).isEqualTo(15),
                () -> assertThat(settings.getMaxStarts()).isEqualTo(30),
                () -> assertThat(settings.getReadyLog().matcher("Started Orders in 2.5 seconds").find()).isTrue(),
                () -> assertThat(settings.getSystems()).isEmpty());
    }

    @Test
    void stopsOnAMistakeNamingIt() {
        assertAll(
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"ready-log\": \"x\"}", ROOT))
                        .hasMessageContaining("has no setting ready-log"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"time_limit\": \"60\"}", ROOT))
                        .hasMessageContaining("time_limit should be a number"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"systems\": [1]}", ROOT))
                        .hasMessageContaining("each of systems should be an object"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse(
                        "{\"systems\": [{\"id\": \"a\", \"adresses\": []}]}", ROOT))
                        .hasMessageContaining("a system has no setting adresses"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("[]", ROOT))
                        .hasMessageContaining("the settings should be an object"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"local_ports\": [\"8080\"]}", ROOT))
                        .hasMessageContaining("each of local_ports should be a number"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"systems\": [{\"id\": \"a\","
                        + " \"schema\": \"guess\"}]}", ROOT)).hasMessageContaining("it may only be infer"));
    }

    // An id names files under the build folder and an H2 database, so it can't reach outside one or add to the other
    @Test
    void takesOnlyPlainIds() {
        assertAll(
                () -> assertThat(TestBenchSettings.parse("{\"systems\": [{\"id\": \"ledger-db_2.eu\","
                        + " \"addresses\": []}]}", ROOT).getSystems().get(0).getId()).isEqualTo("ledger-db_2.eu"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"systems\": [{\"id\": \"../../x\","
                        + " \"addresses\": []}]}", ROOT)).hasMessageContaining("letters, digits"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"systems\": [{\"id\": \"a;INIT=x\","
                        + " \"addresses\": []}]}", ROOT)).hasMessageContaining("'a;INIT=x'"),
                () -> assertThatThrownBy(() -> TestBenchSettings.parse("{\"systems\": [{\"addresses\": []}]}",
                        ROOT)).hasMessageContaining("letters, digits"));
    }

    @Test
    void takesItsSchemaTheLocalPortsAStartMayReachAndItsExercise() throws IOException {
        final TestBenchSettings settings = TestBenchSettings.parse("{\"$schema\": "
                + "\"../schema/airgap-test-bench.schema.json\", \"local_ports\": [6379, 8200], \"exercise\": [\"sh\","
                + " \"testing/call-pages.sh\"], \"systems\": [{\"id\": \"db\", \"schema\": \"infer\"}]}", ROOT);

        assertAll(
                () -> assertThat(settings.getLocalPorts()).containsExactly(6379, 8200),
                () -> assertThat(settings.getExercise()).containsExactly("sh", "testing/call-pages.sh"),
                () -> assertThat(settings.getSystems().get(0).isInferringSchema()).isTrue(),
                () -> assertThat(TestBenchSettings.parse("{}", ROOT).getExercise()).isEmpty(),
                () -> assertThat(TestBenchSettings.parse("{}", ROOT).getLocalPorts()).isEmpty());
    }

    @Test
    void dropsTheSchemaOfOnlyTheSystemsTestBenchChose(@TempDir final Path root) throws IOException {
        final TestBenchSettings settings = TestBenchSettings.parse("{\"systems\": [{\"id\": \"ours\", \"addresses\":"
                + " [\"db.example.invalid:5432\"], \"approach\": \"h2-in-dialect\", \"schema\": \"infer\"},"
                + " {\"id\": \"chosen\", \"addresses\": [\"other.example.invalid:5432\"], \"approach\":"
                + " \"h2-in-dialect\", \"schema\": \"infer\", \"chosen_by\": \"loop: postgresql by its driver\"}]}",
                root.toFile()).withNoSchemaForChosenSystems();
        assertThat(settings.getSystems()).extracting(ExternalSystem::getSchema).containsExactly("infer", null);
    }
}
