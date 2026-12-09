package io.github.fiftieshousewife.airgap.localstart.procedures;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.databases.ProcedureStubs;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After a start, each procedure called in the system's dialect with no stub gets a draft: a function's returned value
// left out, a set placeholder an in parameter typed by its setter, one also registered inout, a literal one typed by
// its kind, one never set an out parameter, unless none was set, when each is an untyped in parameter and the report
// says so; each named as EXEC names it or by position; one case answering anything with nothing, which the loop takes
// as a stub as it is; each call of an Oracle block of several, from its own placeholders. A stubbed procedure, a call
// in another dialect, and a draft already there get none.
class StubDraftsTest {

    private static final String SETTINGS = "{\"systems\": [{\"id\": \"billing\", \"addresses\":"
            + " [\"jdbc:oracle:thin:@db.example.invalid:1521/BILL\"], \"approach\": \"h2-in-dialect\"}]}";

    private static final String[] RECORD = {
        call("a", "billing.Balance", "\"placeholders\":[\"param\",\"param\",\"string\"],\"function\":true"),
        "{\"line\":\"bound\",\"id\":\"a\",\"position\":2,\"set_as\":\"setInt\"}",
        call("b", "billing.post_invoice", "\"placeholders\":[\"param\",\"param\"],\"argument_names\":[\"@note\",\"\"]"),
        "{\"line\":\"bound\",\"id\":\"b\",\"position\":1,\"set_as\":\"setString\"}",
        "{\"line\":\"bound\",\"id\":\"b\",\"position\":1,\"set_as\":\"registerOutParameter\"}",
        call("c", "billing.post", "\"placeholders\":[]"), call("d", "billing.balance", "\"placeholders\":[]"),
        call("f", "billing.refund", "\"placeholders\":[\"param\",\"param\"]"),
        "{\"line\":\"statement\",\"id\":\"e\",\"dialect\":\"sqlserver\",\"procedure\":\"dbo.other\"}"};

    private static List<String> drafted(final Path root, final String... record) throws IOException {
        final File folder = Files.createDirectories(root.resolve("loop")).toFile();
        Files.write(folder.toPath().resolve("stubs-billing.txt"), Arrays.asList("procedure\tbilling.post"),
                StandardCharsets.UTF_8);
        final Path sql = Files.write(root.resolve("calls-sql.jsonl"), Arrays.asList(record), StandardCharsets.UTF_8);
        return StubDrafts.write(LocalStartSettings.parse(SETTINGS, root.toFile()), folder, sql.toFile());
    }

    private static String call(final String id, final String procedure, final String rest) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"dialect\":\"oracle\",\"procedure\":\"" + procedure
                + "\"," + rest + "}";
    }

    private static String draft(final Path root, final String procedure) throws IOException {
        return new String(Files.readAllBytes(root.resolve("loop/stubs/billing/" + procedure + ".json")),
                StandardCharsets.UTF_8);
    }

    @Test
    void draftsEachParameterFromHowTheCallSetIt(@TempDir final Path root) throws IOException {
        final List<String> written = drafted(root, RECORD);
        assertAll(
                () -> assertThat(written).hasSize(3).first().asString()
                        .startsWith("drafted a stub for billing.balance"),
                () -> assertThat(written.get(2)).contains("no parameter was set before the call failed"),
                () -> assertThat(draft(root, "billing.refund")).contains("[{\"name\":\"p1\",\"direction\":\"in\"},"
                        + "{\"name\":\"p2\",\"direction\":\"in\"}]"),
                () -> assertThat(draft(root, "billing.balance")).contains("\"procedure\":\"billing.Balance\","
                        + "\"parameters\":[{\"name\":\"p1\",\"direction\":\"in\",\"type\":\"integer\"},"
                        + "{\"name\":\"p2\",\"direction\":\"in\",\"type\":\"varchar\"}],"
                        + "\"cases\":[{\"answers\":[]}]}"),
                () -> assertThat(draft(root, "billing.post_invoice")).contains("{\"name\":\"@note\",\"direction\":"
                        + "\"inout\",\"type\":\"varchar\"},{\"name\":\"p2\",\"direction\":\"out\"}]"));
    }

    @Test
    void draftsAStubForEachCallOfABlockFromItsOwnPlaceholders(@TempDir final Path root) throws IOException {
        drafted(root, "{\"line\":\"statement\",\"id\":\"g\",\"dialect\":\"oracle\",\"placeholders\":[\"string\","
                + "\"param\",\"param\",\"param\"],\"calls\":[{\"procedure\":\"ctx.set_context\",\"arguments\":2},"
                + "{\"procedure\":\"ctx.set_client\",\"arguments\":2}]}",
                "{\"line\":\"bound\",\"id\":\"g\",\"position\":3,\"set_as\":\"setInt\"}");
        assertAll(
                () -> assertThat(draft(root, "ctx.set_context")).contains("\"parameters\":[{\"name\":\"p1\","
                        + "\"direction\":\"in\",\"type\":\"varchar\"},{\"name\":\"p2\",\"direction\":\"out\"}]"),
                () -> assertThat(draft(root, "ctx.set_client")).contains("\"parameters\":[{\"name\":\"p1\","
                        + "\"direction\":\"out\"},{\"name\":\"p2\",\"direction\":\"in\",\"type\":\"integer\"}]"));
    }

    @Test
    void draftsNoneTwiceNorForAStubbedCallAndTheLoopTakesADraftAsAStub(@TempDir final Path root) throws IOException {
        drafted(root, RECORD);
        final Path kept = Files.createDirectories(root.resolve(ProcedureStubs.FOLDER + "/billing"));
        Files.write(kept.resolve("balance.json"), draft(root, "billing.balance").getBytes(StandardCharsets.UTF_8));
        assertAll(
                () -> assertThat(root.resolve("loop/stubs/billing").toFile().list()).hasSize(3),
                () -> assertThat(drafted(root, RECORD)).isEmpty(),
                () -> assertThat(ProcedureStubs.write(Fixtures.of(root.toFile(), null), root.resolve("loop").toFile(),
                        LocalStartSettings.parse(SETTINGS, root.toFile()).getSystems().get(0))).isFile());
    }
}
