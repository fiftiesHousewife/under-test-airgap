package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Sends the explorer's requests, keeping the application's cookies, as a browser keeps its session, and following its
// redirects. It sends none the settings don't allow, to another host or port than the application's or to an address
// to avoid, even when redirected there: such a request gets status 0.
@SuppressFBWarnings(value = {"URLCONNECTION_SSRF_FD", "IMPROPER_UNICODE"}, justification = "Only the application's"
        + " own address, on this machine, checked by ExploreSettings before each request; header names are ASCII,"
        + " matched in any case as HTTP says")
final class Browser {

    private static final int MOST_BYTES = 1 << 20;
    private static final int REDIRECTS = 5;
    private static final int TIMEOUT_MILLIS = 30_000;
    private static final int AWAIT_SECONDS = 120;

    private final ExploreSettings settings;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    Browser(final ExploreSettings settings) {
        this.settings = settings;
    }

    // The cookie of this name the application last set, if any
    Optional<String> cookie(final String name) {
        return Optional.ofNullable(cookies.get(name));
    }

    // Waits until the application answers at the address, as a server may listen a little after it says it started
    void awaitAnswer(final URL url) throws InterruptedException {
        for (int waited = 0; waited < AWAIT_SECONDS; waited++) {
            try {
                open(url, "").getResponseCode();
                return;
            } catch (IOException notYet) {
                Thread.sleep(1000);
            }
        }
    }

    // The route's answer, or status 0 and no body if it wasn't answered, so one failed request doesn't end the rest
    Page answer(final Route route, final Map<String, String> values) {
        try {
            return send(route, values);
        } catch (IOException unanswered) {
            return new Page(route.getUrl(), 0, "");
        }
    }

    private Page send(final Route route, final Map<String, String> values) throws IOException {
        final String form = encoded(values);
        if ("POST".equals(route.getMethod())) {
            return follow(route.getUrl(), form, 0);
        }
        return follow(form.isEmpty() ? route.getUrl() : Urls.of(route.getUrl() + "?" + form), "", 0);
    }

    // Sends a POST of the form given, or else a GET, and follows where it is redirected, as a GET
    private Page follow(final URL url, final String form, final int redirects) throws IOException {
        if (!settings.allows(url)) {
            return new Page(url, 0, "");
        }
        final HttpURLConnection connection = open(url, form);
        final int status = connection.getResponseCode();
        keepCookies(connection);
        final String location = connection.getHeaderField("Location");
        if (status / 100 == 3 && location != null && redirects < REDIRECTS) {
            return follow(Urls.resolve(url, location), "", redirects + 1);
        }
        return new Page(url, status, body(connection, status));
    }

    private HttpURLConnection open(final URL url, final String form) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        final List<String> sent = new ArrayList<>();
        cookies.forEach((name, value) -> sent.add(name + "=" + value));
        connection.setRequestProperty("Cookie", String.join("; ", sent));
        if (!form.isEmpty()) {
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(form.getBytes(StandardCharsets.UTF_8));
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

    private static String encoded(final Map<String, String> values) throws UnsupportedEncodingException {
        final List<String> pairs = new ArrayList<>();
        for (final Map.Entry<String, String> value : values.entrySet()) {
            pairs.add(URLEncoder.encode(value.getKey(), "UTF-8") + "=" + URLEncoder.encode(value.getValue(), "UTF-8"));
        }
        return String.join("&", pairs);
    }
}
