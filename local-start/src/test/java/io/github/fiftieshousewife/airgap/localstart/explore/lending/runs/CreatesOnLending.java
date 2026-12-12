package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import com.sun.net.httpserver.HttpServer;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.h2.Driver;
import org.h2.tools.Server;

// The creates in the order of the tables (see CreatesRun) run on the small lending API, as on a real application under
// local start: the API served over HTTP, its tables' database over H2's TCP server, listed beside its SQL record as
// the agent lists a stand-in's, and each create at the top level of its document sent in turn
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test's own folder and the jar H2 is loaded from")
final class CreatesOnLending {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private CreatesOnLending() {
    }

    static Map<String, Next> run(final SmallLending lending, final Path folder)
            throws IOException, SQLException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        final HttpServer api = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        api.createContext("/", exchange -> lending.answer(exchange, record));
        api.start();
        final Server database = Server.createTcpServer("-tcpPort", "0", "-tcpDaemon", "-ifExists", "-key",
                "airgapkey", "mem:" + lending.databaseName()).start();
        try {
            listed(folder, lending.databaseName(), database.getPort());
            return CreatesRun.builder().creates(creates(api.getAddress().getPort())).record(record.toFile())
                    .today(TODAY).salt("test").sender(CreatesOnLending::send).start(start()).build().run();
        } finally {
            database.stop();
            api.stop(0);
        }
    }

    // A start whose class path is the test's classes, so the code at a failure's frame is read as an application's
    private static List<String> start() throws IOException {
        try {
            return Arrays.asList("java", "-cp", new File(CreatesOnLending.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI()).getPath(), SmallLending.class.getName());
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
    }

    private static List<Operation> creates(final int port) throws IOException {
        return ApiDocument.operations(TestApplications.resource(SmallLending.class, "small-lending.json"),
                Urls.of(String.format(Locale.ROOT, "http://localhost:%d/", port))).stream()
                .filter(operation -> operation.key().startsWith("POST ") && !operation.key().contains("{"))
                .collect(Collectors.toList());
    }

    // The database in the file the agent writes beside its SQL record for each stand-in it serves
    private static void listed(final Path folder, final String name, final int port) throws IOException {
        final String jar;
        try {
            jar = new File(Driver.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
        Files.write(folder.resolve("calls-h2-servers.jsonl"), Collections.singletonList(String.format(Locale.ROOT,
                "{\"database\":\"jdbc:h2:mem:%s;MODE=PostgreSQL\",\"url\":\"jdbc:h2:tcp://localhost:%d/airgapkey\","
                        + "\"user\":\"sa\",\"h2_jar\":\"%s\"}", name, port, jar)), StandardCharsets.UTF_8);
    }

    private static TrySent send(final Sent sent) throws IOException {
        final HttpRequest.Builder request = HttpRequest.newBuilder(toUri(sent))
                .method(sent.getMethod(), HttpRequest.BodyPublishers.ofString(sent.getBody()));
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
