package io.github.fiftieshousewife.airgap.localstart.servers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.SuppressForbidden;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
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
// path, or one built for it, or else with an empty JSON object, noting the request so a person can record what it
// should get, and logging every exchange. It listens on the loopback address only, on a free port.
@SuppressForbidden("The JDK's own HTTP server, exported by its jdk.httpserver module: a stand-in server needs no library")
final class ResponseServer implements Closeable {

    private static final int CHUNK = 8192;
    private static final String DEFAULT = "default";

    private final HttpServer server;
    private final RecordedResponses responses;
    private final String system;
    private final Exchanges log;
    private final Set<String> notAnswered = Collections.synchronizedSet(new LinkedHashSet<>());
    private final Map<String, RecordedResponses.Answer> builtAnswers = new ConcurrentHashMap<>();

    private ResponseServer(final HttpServer server, final RecordedResponses responses, final Exchanges.Named log) {
        this.server = server;
        this.responses = responses;
        this.system = log.system;
        this.log = log.log;
    }

    static ResponseServer start(final RecordedResponses responses, final Exchanges.Named log) throws IOException {
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final ResponseServer standIn = new ResponseServer(server, responses, log);
        server.createContext("/", standIn::answer);
        server.start();
        return standIn;
    }

    // Returns where it listens, as http://host:port, without a path
    String address() {
        final InetSocketAddress bound = server.getAddress();
        return "http://" + bound.getAddress().getHostAddress() + ":" + bound.getPort();
    }

    int port() {
        return server.getAddress().getPort();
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
        final String answeredBy = answeredBy(method, path);
        final RecordedResponses.Answer answer = DEFAULT.equals(answeredBy) ? RecordedResponses.DEFAULT
                : answerTo(method, path);
        log.note(Exchange.builder().system(system).method(method).path(path)
                .query(exchange.getRequestURI().getRawQuery())
                .requestContentType(exchange.getRequestHeaders().getFirst("Content-Type"))
                .requestBody(new String(readAll(exchange.getRequestBody()), StandardCharsets.UTF_8)).answer(answer)
                .answeredBy(answeredBy).build());
        send(exchange, "HEAD".equals(method), answer);
    }

    // Where the answer comes from: recorded, built, or the default, which notes the request as not answered
    private String answeredBy(final String method, final String path) {
        if (responses.answer(method, path) != null) {
            return "recorded";
        }
        final String request = RecordedResponses.key(method, path);
        if (builtAnswers.containsKey(request)) {
            return "built";
        }
        notAnswered.add(request);
        return DEFAULT;
    }

    private static void send(final HttpExchange exchange, final boolean head, final RecordedResponses.Answer answer)
            throws IOException {
        final byte[] body = answer.getBody().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", answer.getContentType());
        exchange.sendResponseHeaders(answer.getStatus(), head || body.length == 0 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            if (!head) {
                out.write(body);
            }
        }
    }

    private static byte[] readAll(final InputStream in) throws IOException {
        final ByteArrayOutputStream read = new ByteArrayOutputStream();
        final byte[] chunk = new byte[CHUNK];
        for (int n = in.read(chunk); n >= 0; n = in.read(chunk)) {
            read.write(chunk, 0, n);
        }
        return read.toByteArray();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
