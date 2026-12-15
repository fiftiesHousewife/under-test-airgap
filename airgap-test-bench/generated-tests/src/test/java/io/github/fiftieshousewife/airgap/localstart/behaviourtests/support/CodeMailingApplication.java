package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.standins.mail.SmtpClient;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// An application logged in to by a code it mails, as two-factor login is: POST /ask mails a new five-digit code to the
// mail stand-in; POST /validate?token=<code> responds with an access token in access.token, of 32 hexadecimal digits,
// and keeps it as a row of its token table, enabled; POST /invalidate, sent with a token's header, disables the token
// its body holds; and any other request responds 200 only to one whose X-Token header holds the newest token
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the generated filter to log in to")
final class CodeMailingApplication implements Closeable {

    private static final Pattern TOKEN_FIELD = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    private final HttpServer server;
    private final String mail;
    private final AtomicInteger asked = new AtomicInteger();
    private final List<List<String>> tokens = new ArrayList<>();

    CodeMailingApplication(final int mailPort) throws IOException {
        this.mail = "smtp://127.0.0.1:" + mailPort;
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::respond);
        server.start();
    }

    String address() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    int asks() {
        return asked.get();
    }

    String newestCode() {
        return code();
    }

    private String code() {
        return String.valueOf(48_290 + asked.get());
    }

    // The token for the newest code: a UUID made from it, written without its dashes
    private String token() {
        return UUID.nameUUIDFromBytes(code().getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
    }

    // Each row of the token table: its id, the token and whether it is enabled
    synchronized List<List<String>> tokenRows() {
        return tokens.stream().map(ArrayList::new).collect(Collectors.toList());
    }

    private void respond(final HttpExchange exchange) throws IOException {
        final String path = exchange.getRequestURI().getPath();
        if ("/ask".equals(path)) {
            mailCode(exchange);
        } else if ("/validate".equals(path)) {
            validated(exchange);
        } else {
            guarded(path, exchange);
        }
    }

    // A route that needs the newest token
    private void guarded(final String path, final HttpExchange exchange) throws IOException {
        if (!isCurrent(exchange)) {
            sent(exchange, 403, "{}");
        } else if ("/invalidate".equals(path)) {
            invalidated(exchange);
        } else {
            sent(exchange, 200, "{}");
        }
    }

    private void mailCode(final HttpExchange exchange) throws IOException {
        asked.incrementAndGet();
        SmtpClient.send(mail, List.of("EHLO app", "MAIL FROM:<app@example.invalid>", "RCPT TO:<ada@example.invalid>",
                "DATA", "Subject: Your code", "", String.format(Locale.ROOT, "Your code is %s", code()), ".", "QUIT"));
        sent(exchange, 200, "{}");
    }

    private void validated(final HttpExchange exchange) throws IOException {
        if (("token=" + code()).equals(exchange.getRequestURI().getQuery())) {
            synchronized (this) {
                tokens.add(new ArrayList<>(List.of(String.valueOf(tokens.size() + 1), token(), "TRUE")));
            }
            sent(exchange, 200, String.format(Locale.ROOT, "{\"access\": {\"token\": \"%s\"}}", token()));
        } else {
            sent(exchange, 401, "{}");
        }
    }

    private boolean isCurrent(final HttpExchange exchange) {
        return token().equals(exchange.getRequestHeaders().getFirst("X-Token"));
    }

    private void invalidated(final HttpExchange exchange) throws IOException {
        final Matcher field;
        try (InputStream in = exchange.getRequestBody()) {
            field = TOKEN_FIELD.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        final String token = field.find() ? field.group(1) : "";
        synchronized (this) {
            tokens.stream().filter(row -> row.get(1).equals(token)).forEach(row -> row.set(2, "FALSE"));
        }
        sent(exchange, 200, "{}");
    }

    private static void sent(final HttpExchange exchange, final int status, final String body) throws IOException {
        final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
