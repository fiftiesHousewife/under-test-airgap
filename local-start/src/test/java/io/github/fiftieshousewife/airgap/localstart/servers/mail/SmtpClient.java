package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

// Sends SMTP lines to a mail stand-in as a client would, reading each reply that follows a command
@SuppressFBWarnings(value = {"UNENCRYPTED_SOCKET", "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE"}, justification = "The"
        + " mail stand-in on the loopback address; an SSLSocketFactory makes SSLSockets")
public final class SmtpClient {

    private SmtpClient() {
    }

    // Returns every reply line the server sent, the greeting first
    public static List<String> send(final String address, final List<String> lines) throws IOException {
        final URI server = URI.create(address);
        try (Socket socket = new Socket(server.getHost(), server.getPort())) {
            return over(socket, lines);
        }
    }

    // The same in TLS from the start, as SMTPS sends
    public static List<String> sendInTls(final String address, final List<String> lines, final SSLContext tls)
            throws IOException {
        final URI server = URI.create(address);
        try (Socket socket = tls.getSocketFactory().createSocket(server.getHost(), server.getPort())) {
            return over(socket, lines);
        }
    }

    // The same after EHLO and STARTTLS in plain text, the replies to those two first
    public static List<String> sendAfterStartTls(final String address, final List<String> lines, final SSLContext tls)
            throws IOException {
        final URI server = URI.create(address);
        try (Socket socket = new Socket(server.getHost(), server.getPort())) {
            final List<String> replies = new ArrayList<>(over(socket, List.of("EHLO app", "STARTTLS")));
            final SSLSocket secure = (SSLSocket) tls.getSocketFactory().createSocket(socket, server.getHost(),
                    server.getPort(), true);
            secure.startHandshake();
            replies.addAll(talk(lines, reader(secure), writer(secure)));
            return replies;
        }
    }

    private static List<String> over(final Socket socket, final List<String> lines) throws IOException {
        final BufferedReader in = reader(socket);
        final List<String> replies = new ArrayList<>();
        readReply(in, replies);
        replies.addAll(talk(lines, in, writer(socket)));
        return replies;
    }

    private static BufferedReader reader(final Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
    }

    private static Writer writer(final Socket socket) throws IOException {
        return new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
    }

    // Sends each line, reading a reply after each but the lines of a message
    private static List<String> talk(final List<String> lines, final BufferedReader in, final Writer out)
            throws IOException {
        final List<String> replies = new ArrayList<>();
        boolean inData = false;
        for (final String line : lines) {
            out.write(line + "\r\n");
            out.flush();
            inData = inData && !".".equals(line);
            if (!inData) {
                readReply(in, replies);
            }
            inData = inData || "DATA".equals(line);
        }
        return replies;
    }

    // A reply's lines, up to the one whose code is followed by a space rather than a dash
    private static void readReply(final BufferedReader in, final List<String> replies) throws IOException {
        for (String line = in.readLine(); line != null; line = in.readLine()) {
            replies.add(line);
            if (line.length() < 4 || line.charAt(3) != '-') {
                return;
            }
        }
    }
}
