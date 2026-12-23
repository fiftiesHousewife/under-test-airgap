package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.web.HttpBodies;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Value;

/** Sends a replayed try with the login's headers and the id the agent keeps its exceptions and comparisons by. */
@SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD", justification = "Only the application's own address, on this"
        + " machine, checked by ExploreSettings before the replay is sent")
public final class ReplaySending {

    private static final int TIMEOUT_MILLIS = 60_000;

    private ReplaySending() {
    }

    /**
     * @param sent the request, sent only once the caller has checked it is to the application's own address
     * @param login the login's headers
     * @param id the id the agent keeps the request's records by
     * @return the request's status and the response's body
     * @throws IOException if the application can't be reached
     */
    public static Response send(final Sent sent, final Map<String, String> login, final String id) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) sent.getUrl().openConnection();
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestMethod(sent.getMethod());
        login.forEach(connection::setRequestProperty);
        sent.getHeaders().forEach(connection::setRequestProperty);
        connection.setRequestProperty(ServerFaults.ID_HEADER, id);
        HttpBodies.write(connection, sent.getContentType(), sent.getBody());
        final int status = connection.getResponseCode();
        return new Response(status, HttpBodies.read(connection, status));
    }

    /** A response: its status and its body. */
    @Value
    public static class Response {
        int status;
        String body;

        // The status and the response's text, at most the longest
        Map<String, Object> shown(final int longest) {
            final Map<String, Object> shown = new LinkedHashMap<>();
            shown.put("status", status);
            shown.put("response", body.length() <= longest ? body : body.substring(0, longest));
            return shown;
        }
    }
}
