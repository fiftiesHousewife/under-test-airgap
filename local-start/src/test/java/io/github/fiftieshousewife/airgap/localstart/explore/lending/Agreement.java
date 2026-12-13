package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import com.sun.net.httpserver.HttpServer;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

// One case's body sent to the small lending API and to the application, and where what they say about its fields
// differs (see LendingAgreementTest)
@SuppressForbidden("The JDK's own HTTP server, as the small lending API checked against an application")
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A folder of bodies the person running the test gives")
public final class Agreement implements AutoCloseable {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private final HttpServer mock;
    private final String url;
    private final List<AgreedSql> sql;

    private Agreement(final HttpServer mock, final String url, final List<AgreedSql> sql) {
        this.mock = mock;
        this.url = url;
        this.sql = sql;
    }

    public static Agreement serving(final SmallLending lending, final Path folder, final String url)
            throws IOException {
        final HttpServer mock = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        mock.createContext("/", exchange -> lending.answer(exchange, folder.resolve("calls-sql.jsonl")));
        mock.start();
        return new Agreement(mock, url, AgreedSql.of(folder.resolve("calls-sql.jsonl").toFile(),
                System.getenv("AIRGAP_AGREEMENT_RECORD")));
    }

    public List<String> gaps(final Map<?, ?> create) throws IOException, InterruptedException {
        final String path = String.valueOf(create.get("path"));
        final Map<?, ?> real = (Map<?, ?>) JsonText.parse(new String(Files.readAllBytes(Paths.get(
                System.getenv("AIRGAP_AGREEMENT_BODIES"), path.substring(1) + ".json")), StandardCharsets.UTF_8));
        final List<String> gaps = new ArrayList<>();
        for (final Object each : (List<?>) create.get("cases")) {
            final Map<?, ?> one = (Map<?, ?>) each;
            final Set<String> about = AgreedSql.namesOf((List<?>) one.get("about"));
            final List<String> traced = AgreedSql.valuesOf(((Map<?, ?>) one.get("change")).values());
            final Set<String> mocked = sql.get(0).during(() -> said(send(mockUrl(path), changed((Map<?, ?>) create
                    .get("valid"), one)), about), traced);
            final Set<String> really = sql.get(1).during(() -> said(send(URI.create(url + path), changed(real, one)),
                    about), traced);
            if (!mocked.equals(really)) {
                gaps.add(String.format(Locale.ROOT, "%s %s: the small API says %s, the application %s", path,
                        one.get("what"), mocked, really));
            }
        }
        return gaps;
    }

    // The valid body with the case's change: a field set to null is left out
    private static Map<Object, Object> changed(final Map<?, ?> valid, final Map<?, ?> one) {
        final Map<Object, Object> body = new LinkedHashMap<>(valid);
        ((Map<?, ?>) one.get("change")).forEach((field, value) -> {
            if (value == null) {
                body.remove(field);
            } else {
                body.put(field, value);
            }
        });
        return body;
    }

    // The status, and each error about one of the fields, as field:code, the code being what follows the field in its
    // long code
    private static Set<String> said(final HttpResponse<String> response, final Set<String> about) {
        final Set<String> said = new TreeSet<>();
        said.add(String.format(Locale.ROOT, "status:%d", response.statusCode()));
        for (final Object each : errorsIn(response.body())) {
            final Map<?, ?> error = (Map<?, ?>) each;
            final String field = String.valueOf(error.get("parameterName"));
            if (about.contains(field)) {
                said.add(String.format(Locale.ROOT, "%s:%s", field, codeAfter(field, error)));
            }
        }
        return said;
    }

    private static List<?> errorsIn(final String response) {
        final Object parsed = response.isEmpty() ? null : JsonText.parse(response);
        final Object errors = parsed instanceof Map ? ((Map<?, ?>) parsed).get("errors") : null;
        return errors instanceof List ? (List<?>) errors : new ArrayList<>();
    }

    private static String codeAfter(final String field, final Map<?, ?> error) {
        final String code = String.valueOf(error.get("userMessageGlobalisationCode"));
        final int at = code.indexOf("." + field + ".");
        return at < 0 ? code : code.substring(at + field.length() + 2);
    }

    private URI mockUrl(final String path) {
        return URI.create(String.format(Locale.ROOT, "http://localhost:%d/api%s", mock.getAddress().getPort(), path));
    }

    private HttpResponse<String> send(final URI to, final Map<Object, Object> body)
            throws IOException, InterruptedException {
        final HttpRequest.Builder request = HttpRequest.newBuilder(to).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JsonWriting.of(body)));
        Optional.ofNullable(System.getenv("AIRGAP_AGREEMENT_HEADERS")).ifPresent(headers -> {
            for (final String header : headers.split(";")) {
                final String[] parts = header.split("=", 2);
                request.header(parts[0].trim(), parts[1].trim());
            }
        });
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Override
    public void close() {
        mock.stop(0);
    }
}
