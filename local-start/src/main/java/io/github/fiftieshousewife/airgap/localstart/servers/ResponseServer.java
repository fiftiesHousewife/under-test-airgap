package io.github.fiftieshousewife.airgap.localstart.servers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

// A stand-in for an HTTP system, on this machine: answers each request with the answer recorded for its method and
// path, or else with an empty JSON object, noting the request so a person can record what it should get. It listens
// on the loopback address only, on a free port.
final class ResponseServer implements Closeable {

    private final HttpServer server;
    private final RecordedResponses responses;
    private final Set<String> notAnswered = Collections.synchronizedSet(new LinkedHashSet<>());
    private final Map<String, RecordedResponses.Answer> builtAnswers = new ConcurrentHashMap<>();

    private ResponseServer(final HttpServer server, final RecordedResponses responses) {
        this.server = server;
        this.responses = responses;
    }

    static ResponseServer start(final RecordedResponses responses) throws IOException {
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final ResponseServer standIn = new ResponseServer(server, responses);
        server.createContext("/", standIn::answer);
        server.start();
        return standIn;
    }

    // Returns where it listens, as http://host:port, without a path
    String address() {
        final InetSocketAddress bound = server.getAddress();
        return "http://" + bound.getAddress().getHostAddress() + ":" + bound.getPort();
    }

    // Returns the requests it had no recorded answer for, as "METHOD path", in the order first made
    List<String> unanswered() {
        synchronized (notAnswered) {
            return new ArrayList<>(notAnswered);
        }
    }

    // Returns the recorded or built answer to a request, or null if it has none
    RecordedResponses.Answer answerTo(final String method, final String path) {
        final RecordedResponses.Answer recorded = responses.answer(method, path);
        return recorded == null ? builtAnswers.get(RecordedResponses.key(method, path)) : recorded;
    }

    // From now on, answers the request, "METHOD path", with a built answer
    void serve(final String request, final RecordedResponses.Answer answer) {
        builtAnswers.put(request, answer);
        notAnswered.remove(request);
    }

    // Returns the answers built for it, by "METHOD path"
    Map<String, RecordedResponses.Answer> built() {
        return new TreeMap<>(builtAnswers);
    }

    private void answer(final HttpExchange exchange) throws IOException {
        final String method = exchange.getRequestMethod();
        final String path = exchange.getRequestURI().getPath();
        RecordedResponses.Answer answer = answerTo(method, path);
        if (answer == null) {
            notAnswered.add(RecordedResponses.key(method, path));
            answer = RecordedResponses.DEFAULT;
        }
        final byte[] body = answer.getBody().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", answer.getContentType());
        exchange.sendResponseHeaders(answer.getStatus(), "HEAD".equals(method) || body.length == 0 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            if (!"HEAD".equals(method)) {
                out.write(body);
            }
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
