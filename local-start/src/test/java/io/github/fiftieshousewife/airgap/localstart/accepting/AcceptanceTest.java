package io.github.fiftieshousewife.airgap.localstart.accepting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AcceptanceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC);

    private static void write(final Path file, final String text) throws IOException {
        Files.createDirectories(file.toAbsolutePath().resolveSibling("."));
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(final Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static List<String> accepted(final Path root) throws IOException, InterruptedException {
        return Acceptance.builder().root(root.toFile()).folder(root.resolve("loop").toFile()).clock(CLOCK).build()
                .accept();
    }

    @Test
    void acceptsWhatIsCleanAndNamesWhyNotForTheRest(@TempDir final Path root) throws IOException,
            InterruptedException {
        final Path loop = root.resolve("loop");
        write(loop.resolve("schemas/orders.sql"), "CREATE TABLE orders (id bigint);\n");
        write(loop.resolve("schemas/orders.changelog.sql"), "-- liquibase formatted sql\n");
        write(loop.resolve("schemas/ledger.sql"), "CREATE TABLE ledger (id bigint);\n");
        write(loop.resolve("stand-ins/rates.json"), "{\"responses\": []}");
        write(loop.resolve("stand-ins/quotes.json"), "{\"responses\": []}");
        write(loop.resolve("h2-compatibility.json"), "{\"systems\": {\"orders\": {\"judged\": 2, \"compiled\": 1,"
                + " \"skipped\": 1}, \"ledger\": {\"judged\": 3, \"compiled\": 2, \"skipped\": 0}}}");
        write(loop.resolve("stand-in-exchanges.jsonl"), "{\"system\": \"quotes\", \"answered_by\": \"default\"}\n"
                + "{\"system\": \"rates\", \"answered_by\": \"built\"}\n");
        final List<String> rows = accepted(root);
        assertAll(
                () -> assertThat(rows).containsExactly(
                        "[-] not accepted an inferred schema for ledger: 1 of 3 statements don't compile in H2 with it",
                        "[+] accepted an inferred schema for orders, into " + root.resolve(
                                "testing/airgap-schemas/orders.sql").toFile(),
                        "[-] not accepted built answers for quotes: 1 requests got the default empty answer",
                        "[+] accepted built answers for rates, into " + root.resolve(
                                "testing/airgap-stand-ins/rates.json").toFile()),
                () -> assertThat(read(root.resolve("testing/airgap-schemas/orders.sql")))
                        .startsWith("-- accepted_by: loop, clean").endsWith("CREATE TABLE orders (id bigint);\n"),
                () -> assertThat(read(root.resolve("testing/airgap-stand-ins/rates.json")))
                        .startsWith("{\"accepted_by\": \"loop, clean").endsWith("\"responses\": []}"),
                () -> assertThat(read(root.resolve(AcceptedLog.FILE))).contains(
                        "{\"time\":\"2030-01-01T00:00:00Z\",\"what\":\"an inferred schema\",\"system\":\"orders\","
                                + "\"accepted\":true,\"into\":\"testing/airgap-schemas/orders.sql\"}"));
    }

    @Test
    void neverWritesOverAFileTheProjectKeeps(@TempDir final Path root) throws IOException, InterruptedException {
        write(root.resolve("loop/schemas/orders.sql"), "CREATE TABLE orders (id bigint);\n");
        write(root.resolve("loop/h2-compatibility.json"), "{\"systems\": {\"orders\": {\"judged\": 1,"
                + " \"compiled\": 1}}}");
        write(root.resolve("testing/airgap-schemas/orders.sql"), "CREATE TABLE orders (id integer);\n");
        final List<String> rows = accepted(root);
        assertAll(
                () -> assertThat(rows).singleElement().asString().contains("the project keeps another"),
                () -> assertThat(read(root.resolve("testing/airgap-schemas/orders.sql")))
                        .isEqualTo("CREATE TABLE orders (id integer);\n"));
    }

    @Test
    void keepsTheExplorersBehavioursOnlyIfASecondLaunchReplaysThemAllAsApproved(@TempDir final Path root)
            throws IOException, InterruptedException {
        final Path stable = root.resolve("stable");
        write(stable.resolve("loop/behaviours.json"), "{\"request\": {\"method\": \"GET\", \"path\": \"/\"}}\n");
        final List<String> kept = Acceptance.builder().root(stable.toFile()).folder(stable.resolve("loop").toFile())
                .clock(CLOCK).relaunch(() -> write(stable.resolve("loop/explore.jsonl"),
                        "{\"replay\": {\"replayed\": 1, \"as_approved\": 1, \"differed\": []}}\n")).build().accept();
        final Path unstable = root.resolve("unstable");
        write(unstable.resolve("loop/behaviours.json"), "{\"request\": {\"method\": \"GET\", \"path\": \"/\"}}\n");
        final List<String> dropped = Acceptance.builder().root(unstable.toFile())
                .folder(unstable.resolve("loop").toFile()).clock(CLOCK).relaunch(() -> write(unstable.resolve(
                        "loop/explore.jsonl"), "{\"replay\": {\"replayed\": 1, \"as_approved\": 0}}\n")).build()
                .accept();
        assertAll(
                () -> assertThat(kept).containsExactly("[+] accepted the explorer's behaviours, into "
                        + stable.resolve("testing/airgap-behaviours.json").toFile()),
                () -> assertThat(dropped).containsExactly("[-] not accepted the explorer's behaviours: 1 of 1"
                        + " answered otherwise on a second launch"),
                () -> assertThat(unstable.resolve("testing/airgap-behaviours.json")).doesNotExist(),
                () -> assertThat(read(stable.resolve(AcceptedLog.FILE))).contains(
                        "\"into\":\"testing/airgap-behaviours.json\""));
    }
}
