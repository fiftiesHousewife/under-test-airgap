package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.function.Supplier;

/** Sends a create's try over HTTP, with the headers that log it in and the try's own, its id among them. */
public final class HttpSender implements CreatesRun.Sender {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private final Supplier<Map<String, String>> headers;

    /** @param headers the headers that log each request in, as they are when it is sent */
    public HttpSender(final Supplier<Map<String, String>> headers) {
        this.headers = headers;
    }

    @Override
    public TrySent send(final String ignoredRoute, final Map<String, String> ignoredBody, final Sent sent)
            throws IOException {
        return send(sent);
    }

    /**
     * @param sent the try
     * @return its status, the text of its response and its id
     * @throws IOException if it couldn't be sent
     */
    public TrySent send(final Sent sent) throws IOException {
        try {
            final HttpResponse<String> response = CLIENT.send(request(sent), HttpResponse.BodyHandlers.ofString());
            return TrySent.builder().status(response.statusCode()).text(response.body()).lines("")
                    .requestId(sent.getHeaders().getOrDefault(ServerFaults.ID_HEADER, "")).build();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(interrupted);
        }
    }

    private HttpRequest request(final Sent sent) throws IOException {
        try {
            final HttpRequest.Builder request = HttpRequest.newBuilder(sent.getUrl().toURI())
                    .method(sent.getMethod(), HttpRequest.BodyPublishers.ofString(sent.getBody()));
            headers.get().forEach(request::header);
            sent.getHeaders().forEach(request::header);
            if (sent.getContentType() != null) {
                request.header("Content-Type", sent.getContentType());
            }
            return request.build();
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
    }
}
