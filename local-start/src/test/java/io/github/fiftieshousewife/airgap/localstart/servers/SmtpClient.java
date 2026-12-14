package io.github.fiftieshousewife.airgap.localstart.servers;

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

// Sends SMTP lines to a mail stand-in as a client would, reading each reply that follows a command
@SuppressFBWarnings(value = "UNENCRYPTED_SOCKET", justification = "The mail stand-in on the loopback address")
public final class SmtpClient {

    private SmtpClient() {
    }

    // Returns every reply line the server sent, the greeting first
    public static List<String> send(final String address, final List<String> lines) throws IOException {
        final URI server = URI.create(address);
        final List<String> replies = new ArrayList<>();
        try (Socket socket = new Socket(server.getHost(), server.getPort());
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(),
                        StandardCharsets.UTF_8));
                Writer out = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)) {
            readReply(in, replies);
            replies.addAll(talk(lines, in, out));
        }
        return replies;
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
