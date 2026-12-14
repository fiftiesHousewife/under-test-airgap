package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.servers.Login;
import io.github.fiftieshousewife.airgap.localstart.web.HttpBodies;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

// Sends the explorer's requests, keeping the application's cookies, as a browser keeps its session, and following its
// redirects. It sends none the settings don't allow, to another host or port than the application's or to an address
// to avoid, even when redirected there, nor one whose path holds a part in braces, {id}: such a request gets status 0.
@SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD", justification = "Only the application's own address, on this"
        + " machine, checked by ExploreSettings before each request")
final class Browser {

    private static final int REDIRECTS = 5;
    private static final int TIMEOUT_MILLIS = 30_000;
    private static final int AWAIT_SECONDS = 120;

    private final ExploreSettings settings;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private final Cookies cookies = new Cookies();
    private final ServerFaults faults;
    private final String user;

    // login: its headers sent with every request before the settings' own, which replace one of the same name.
    // Each request is sent with an id, under which the agent keeps the exceptions it meets (see ServerFaults)
    Browser(final ExploreSettings settings, final Login login, final File folder) throws IOException {
        this.settings = settings;
        this.faults = new ServerFaults(folder);
        this.headers.putAll(login.getHeaders());
        this.user = login.getUser();
        this.headers.putAll(settings.getHeaders());
    }

    // Sends the header with every request from now on, unless one of its name is sent already
    boolean keepHeader(final String name, final String value) {
        return headers.putIfAbsent(name, value) == null;
    }

    // The cookie of this name the application last set, if any
    Optional<String> cookie(final String name) {
        return cookies.named(name);
    }

    // Posts the login the settings hold, if any, after a request to the start page for the cookies a login needs, such
    // as a CSRF token, so what only a logged-in user may read, such as an API document, can be read
    void logIn(final URL start) throws IOException {
        final Optional<Route> login = Requests.login(settings);
        if (login.isPresent()) {
            text(start);
            answer(login.get(), settings.getValues());
        }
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
            return answer(route, values, Requests.of(route, values));
        } catch (IOException unmade) {
            return new Page(route.getUrl(), 0, "");
        }
    }

    // The response to a request made elsewhere for the route and its values, as a create's try is (see CreatesRun)
    Page answer(final Route route, final Map<String, String> values, final Sent sent) {
        try {
            return faults.read(follow(sent, 0), route, values);
        } catch (IOException unanswered) {
            return new Page(route.getUrl(), 0, "");
        }
    }

    // The ids each request is sent with, which a create's tries take from too, so no two requests share one
    // The name of the user the requests are logged in as, if a login gave one
    String loggedInAs() {
        return user;
    }

    ServerFaults serverFaults() {
        return faults;
    }

    // Sends the request, and follows where it is redirected, as a GET
    private Page follow(final Sent sent, final int redirects) throws IOException {
        if (!isSendable(sent.getUrl())) {
            return new Page(sent.getUrl(), 0, "");
        }
        final HttpURLConnection connection = open(sent);
        final int status = connection.getResponseCode();
        final boolean set = cookies.keepFrom(connection);
        final String location = connection.getHeaderField("Location");
        if (status / 100 == 3 && location != null && redirects < REDIRECTS) {
            return follow(Requests.get(Urls.resolve(sent.getUrl(), location)), redirects + 1).withCookieSet(set);
        }
        return new Page(sent.getUrl(), status, HttpBodies.read(connection, status)).withCookieSet(set);
    }

    private boolean isSendable(final URL url) {
        return settings.allows(url) && Urls.unfilled(url.getPath()).isEmpty();
    }

    // A connection sending the request, with the cookies and headers kept, and the request's own headers beside
    private HttpURLConnection open(final Sent sent) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) sent.getUrl().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestMethod(sent.getMethod());
        cookies.headers().forEach(connection::setRequestProperty);
        headers.forEach(connection::setRequestProperty);
        sent.getHeaders().forEach(connection::setRequestProperty);
        if (!sent.getHeaders().containsKey(ServerFaults.ID_HEADER)) {
            connection.setRequestProperty(ServerFaults.ID_HEADER, faults.nextId());
        }
        HttpBodies.write(connection, sent.getContentType(), sent.getBody());
        return connection;
    }
}
