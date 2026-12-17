package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparedValues;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparisonRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateRequests;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.settings.TestBenchSettings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Sends one try of a create again, by the id the explorer sent it with, to the application the test bench keeps
 * running, with any field's value changed or the field left out, and writes what it got: its status, its response and
 * the values the comparisons its code made show for each field (see {@link ComparedValues}). One line of {@code
 * replays.jsonl} in the loop's folder for each replay, so a person or an assistant sees in seconds whether a value
 * clears a rule, without a drive. The try is built as the explorer builds it, from the API document the loop saved;
 * the login is the explore settings' headers, with the token a login by a mailed code got, so an application that logs
 * in through a form isn't replayed. Run as {@code ReplayTry <project folder> <loop folder> <request id> [<field
 * path>=<value> | -<field path> ...]}.
 */
public final class ReplayTry {

    static final String FILE = "replays.jsonl";
    private static final int LONGEST = 4000;

    private ReplayTry() {
    }

    /**
     * @param arguments the project's folder, the loop's folder, the try's request id, then each changed value
     * @throws IOException if a file can't be read or written, or the try can't be sent
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folders the person running it names")
    public static void main(final String... arguments) throws IOException {
        final File loop = new File(arguments[1]);
        final TriedLine tried = TriedLine.of(new File(loop, "explore.jsonl"), arguments[2]);
        final ExploreSettings settings = TestBenchSettings.read(new File(arguments[0])).getExplore();
        final Map<String, String> values = tried.valuesWith(settings.getValues(),
                Arrays.asList(arguments).subList(3, arguments.length));
        final Sent request = allowed(settings, new CreateRequests(tried.operationIn(ApiDocument.operations(
                new String(Files.readAllBytes(new File(loop, "api-document.json").toPath()), StandardCharsets.UTF_8),
                settings.getBase()), values)).request(values));
        final String id = String.format(Locale.ROOT, "replay-%s-%d", arguments[2], replaysIn(loop) + 1);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("replayed", arguments[2]);
        line.put("id", id);
        line.put("values", values);
        line.putAll(ReplaySending.send(request, login(settings, loop), id).shown(LONGEST));
        line.put("compared", ComparedValues.of(new ComparisonRecords(loop).of(id), values,
                TriedLine.lastParts(values.keySet())));
        Files.write(new File(loop, FILE).toPath(), (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // The explore settings' headers, and the token the explorer's login by a mailed code got, in the headers it goes in
    private static Map<String, String> login(final ExploreSettings settings, final File loop) throws IOException {
        final Map<String, String> headers = new LinkedHashMap<>(settings.getHeaders());
        headers.putAll(RecordedLogin.headersIn(loop));
        return headers;
    }

    // The request, if it goes to the application's own address, as the explorer's requests do
    private static Sent allowed(final ExploreSettings settings, final Sent request) throws IOException {
        if (!settings.allows(request.getUrl())) {
            throw new IOException(String.format(Locale.ROOT, "%s isn't the application's own address",
                    request.getUrl()));
        }
        return request;
    }

    // How many replays the loop's folder holds, so each replay's id is new
    private static long replaysIn(final File loop) throws IOException {
        final File replays = new File(loop, FILE);
        return replays.exists() ? Files.readAllLines(replays.toPath(), StandardCharsets.UTF_8).size() : 0;
    }
}
