package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Sends the explorer's requests, keeping the application's cookies, as a browser keeps its session, and following its
// redirects. It sends none the settings don't allow, to another host or port than the application's or to an address
// to avoid, even when redirected there, nor one whose path holds a part in braces, {id}: such a request gets status 0.
@SuppressFBWarnings(value = {"URLCONNECTION_SSRF_FD", "IMPROPER_UNICODE"}, justification = "Only the application's"
        + " own address, on this machine, checked by ExploreSettings before each request; header names are ASCII,"
        + " matched in any case as HTTP says")
final class Browser {

    private static final int MOST_BYTES = 1 << 20;
    private static final int REDIRECTS = 5;
    private static final int TIMEOUT_MILLIS = 30_000;
    private static final int AWAIT_SECONDS = 120;

    private final ExploreSettings settings;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private final Map<String, String> cookies = new LinkedHashMap<>();

    // headers: sent with every request before the settings' own, which replace one of the same name: a login's token
    Browser(final ExploreSettings settings, final Map<String, String> headers) {
        this.settings = settings;
        this.headers.putAll(headers);
        this.headers.putAll(settings.getHeaders());
    }

    // The cookie of this name the application last set, if any
    Optional<String> cookie(final String name) {
        return Optional.ofNullable(cookies.get(name));
    }

    // Waits until the application answers at the address, as a server may listen a little after it says it started
    void awaitAnswer(final URL url) throws InterruptedException {
        for (int waited = 0; waited < AWAIT_SECONDS; waited++) {
            try {
                open(Requests.get(url)).getResponseCode();
                return;
            } catch (IOException notYet) {
                Thread.sleep(1000);
            }
        }
    }

    // The text the application answers a GET of the address with, if it answers 200; else empty
    String text(final URL url) {
        final Page page = answer(Route.mapped("GET", url), Collections.<String, String>emptyMap());
        return page.getStatus() == 200 ? page.getBody() : "";
    }

    // The route's answer, or status 0 and no body if it wasn't answered, so one failed request doesn't end the rest
    Page answer(final Route route, final Map<String, String> values) {
        try {
            return follow(Requests.of(route, values), 0);
        } catch (IOException unanswered) {
            return new Page(route.getUrl(), 0, "");
        }
    }

    // Sends the request, and follows where it is redirected, as a GET
    private Page follow(final Sent sent, final int redirects) throws IOException {
        if (!isSendable(sent.getUrl())) {
            return new Page(sent.getUrl(), 0, "");
        }
        final HttpURLConnection connection = open(sent);
        final int status = connection.getResponseCode();
        keepCookies(connection);
        final String location = connection.getHeaderField("Location");
        if (status / 100 == 3 && location != null && redirects < REDIRECTS) {
            return follow(Requests.get(Urls.resolve(sent.getUrl(), location)), redirects + 1);
        }
        return new Page(sent.getUrl(), status, body(connection, status));
    }

    private boolean isSendable(final URL url) {
        return settings.allows(url) && Urls.unfilled(url.getPath()).isEmpty();
    }

    // A connection sending the request, with the cookies kept and the settings' headers, which a request's own
    // headers, an operation's, are sent beside
    private HttpURLConnection open(final Sent sent) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) sent.getUrl().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestMethod(sent.getMethod());
        final List<String> kept = new ArrayList<>();
        cookies.forEach((name, value) -> kept.add(name + "=" + value));
        connection.setRequestProperty("Cookie", String.join("; ", kept));
        headers.forEach(connection::setRequestProperty);
        sent.getHeaders().forEach(connection::setRequestProperty);
        if (!sent.getContentType().isEmpty()) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", sent.getContentType());
            try (OutputStream out = connection.getOutputStream()) {
                out.write(sent.getBody().getBytes(StandardCharsets.UTF_8));
            }
        }
        return connection;
    }

    // Keeps each cookie the answer sets, by its header named in any case, as header names are
    private void keepCookies(final HttpURLConnection connection) {
        connection.getHeaderFields().forEach((name, values) -> {
            if ("set-cookie".equalsIgnoreCase(name)) {
                values.forEach(this::keep);
            }
        });
    }

    private void keep(final String cookie) {
        final String pair = cookie.split(";", 2)[0];
        final int equals = pair.indexOf('=');
        if (equals > 0) {
            cookies.put(pair.substring(0, equals).trim(), pair.substring(equals + 1).trim());
        }
    }

    private static String body(final HttpURLConnection connection, final int status) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
            final byte[] buffer = new byte[8192];
            for (int read = in == null ? -1 : in.read(buffer); read >= 0 && bytes.size() < MOST_BYTES;
                    read = in.read(buffer)) {
                bytes.write(buffer, 0, read);
            }
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }
}
