package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.login.HeaderLogin;
import io.github.fiftieshousewife.airgap.localstart.explore.login.KeptHeaders;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.servers.Login;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * The creates in the order of the tables (see CreatesRun) run on the small lending API, as on a real application under
 * local start: the API served over HTTP, its tables' database over H2's TCP server, listed beside its SQL record as
 * the agent lists a stand-in's, and each create at the top level of its document sent in turn.
 */
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
public final class CreatesOnLending {

    static final String WAITING_FOR_COMPARED_VALUES = "POST /api/templates";
    static final String WAITING_FOR_VALUES_FROM_DATA = "POST /api/hooks";
    static final List<String> SERVED_WITH_TWO_FACTOR = List.of("POST /api/twofactor", "POST /api/twofactor/validate",
            "POST /api/twofactor/invalidate");
    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private CreatesOnLending() {
    }

    /**
     * @param lending the small lending API, served for the run
     * @param folder where the run's records are written
     * @return how each create ended, by its method and path
     */
    public static Map<String, Next> run(final SmallLending lending, final Path folder)
            throws IOException, SQLException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        final HttpServer api = served(lending, record);
        final LendingDatabase database = LendingDatabase.served(lending, folder);
        final KeptHeaders kept = new KeptHeaders(Map.of(), Map.of());
        final HeaderLogin login = HeaderLogin.of(lending.start(), folder.toFile(), kept::keep);
        try {
            final List<Operation> posts = posts(api.getAddress().getPort());
            return login.after(posts.stream().filter(operation -> !operation.key().contains("{"))
                    .collect(Collectors.toList()), creates -> ran(CreatesRun.builder().creates(creates).others(posts)
                    .record(record.toFile()).today(TODAY).salt("test" + RUNS.incrementAndGet())
                    .sender(login.watching((ignoredRoute, ignoredBody, sent) -> send(sent, kept)))
                    .start(lending.start()).user(Login.SUBJECT).faults(new ServerFaults(folder.toFile()))
                    .endsTheSurvey(login::endsTheSurvey).build()),
                    ignoredCreates -> { });
        } finally {
            database.stop();
            api.stop(0);
        }
    }

    private static HttpServer served(final SmallLending lending, final Path record) throws IOException {
        final HttpServer api = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        api.createContext("/", exchange -> lending.answer(exchange, record));
        api.start();
        return api;
    }

    private static List<Operation> posts(final int port) throws IOException {
        return ApiDocument.operations(TestApplications.resource(SmallLending.class, "small-lending.json"),
                Urls.of(String.format(Locale.ROOT, "http://localhost:%d/", port))).stream()
                .filter(operation -> operation.key().startsWith("POST "))
                .collect(Collectors.toList());
    }

    // How each create ended, as the explorer runs them (see CreatesFirst)
    private static Map<String, Next> ran(final CreatesRun run) throws IOException {
        try {
            return run.run();
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private static TrySent send(final Sent sent, final KeptHeaders kept) throws IOException {
        final HttpRequest.Builder request = HttpRequest.newBuilder(toUri(sent))
                .method(sent.getMethod(), HttpRequest.BodyPublishers.ofString(sent.getBody()));
        kept.all().forEach(request::header);
        sent.getHeaders().forEach(request::header);
        if (sent.getContentType() != null) {
            request.header("Content-Type", sent.getContentType());
        }
        try {
            final HttpResponse<String> response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return TrySent.builder().status(response.statusCode()).text(response.body()).lines("").build();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(interrupted);
        }
    }

    private static URI toUri(final Sent sent) throws IOException {
        try {
            return sent.getUrl().toURI();
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
    }
}
