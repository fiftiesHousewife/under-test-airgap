package io.github.fiftieshousewife.airgap.standins.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.SSLSocket;

// One SMTP conversation with a mail stand-in, each command answered as a server that takes every message would (see
// SmtpCommands). It takes a connection opened in TLS, and offers STARTTLS on one opened in plain text where the
// application trusts its certificate (see MailTls); a client that requires STARTTLS otherwise ends the conversation,
// as the mail log shows.
@SuppressFBWarnings(value = {"IMPROPER_UNICODE", "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE"}, justification = "SMTP's"
        + " commands are ASCII; an SSLSocketFactory makes SSLSockets")
final class SmtpSession {

    private final MailSink sink;
    private final MailTls tls;
    private final List<String> to = new ArrayList<>();
    private Socket socket;
    private BufferedReader in;
    private Writer out;
    private String from = "";
    private boolean open = true;

    private SmtpSession(final MailSink sink, final MailTls tls) {
        this.sink = sink;
        this.tls = tls;
    }

    // Holds the conversation on the connection until the client quits or leaves
    static void over(final Socket connection, final MailSink sink, final MailTls tls) {
        try (Socket closing = connection) {
            final TlsOpening opened = TlsOpening.of(closing, tls.getContext());
            final SmtpSession session = new SmtpSession(sink, tls);
            session.talkOver(opened.opened(), opened.input());
            session.run();
        } catch (IOException left) {
            // The client closed the connection, or its TLS handshake failed: the conversation is over
        }
    }

    private void talkOver(final Socket talking, final InputStream input) throws IOException {
        socket = talking;
        in = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        final OutputStream output = talking.getOutputStream();
        out = new OutputStreamWriter(output, StandardCharsets.UTF_8);
    }

    private void run() throws IOException {
        reply("220 airgap mail stand-in");
        String line = in.readLine();
        while (line != null) {
            answer(line);
            line = open ? in.readLine() : null;
        }
    }

    private void answer(final String line) throws IOException {
        final int space = line.indexOf(' ');
        SmtpCommands.answer(this, (space < 0 ? line : line.substring(0, space)).toUpperCase(Locale.ROOT),
                space < 0 ? "" : line.substring(space + 1).trim());
    }

    void hello() throws IOException {
        if (tls.isOffered() && !(socket instanceof SSLSocket)) {
            reply("250-airgap", "250-STARTTLS", "250-AUTH PLAIN LOGIN", "250 8BITMIME");
        } else {
            reply("250-airgap", "250-AUTH PLAIN LOGIN", "250 8BITMIME");
        }
    }

    // The conversation carried on in TLS from here, as STARTTLS asks
    void startTls() throws IOException {
        if (!tls.isOffered() || socket instanceof SSLSocket) {
            reply("454 TLS not available");
            return;
        }
        reply("220 Ready to start TLS");
        final SSLSocket secure = (SSLSocket) tls.getContext().getSocketFactory().createSocket(socket,
                socket.getInetAddress().getHostAddress(), socket.getPort(), true);
        secure.setUseClientMode(false);
        secure.startHandshake();
        talkOver(secure, secure.getInputStream());
        reset();
    }

    void mailFrom(final String argument) throws IOException {
        from = MailAddress.of(argument);
        to.clear();
        reply(SmtpCommands.okReply());
    }

    void recipient(final String argument) throws IOException {
        to.add(MailAddress.of(argument));
        reply(SmtpCommands.okReply());
    }

    void data() throws IOException {
        reply("354 End data with <CR><LF>.<CR><LF>");
        final StringBuilder message = new StringBuilder();
        for (String line = in.readLine(); line != null && !".".equals(line); line = in.readLine()) {
            message.append(MailText.unstuffed(line)).append('\n');
        }
        sink.taken(from, new ArrayList<>(to), message.toString());
        reset();
        reply(SmtpCommands.okReply());
    }

    void reset() {
        from = "";
        to.clear();
    }

    void quit() throws IOException {
        open = false;
        reply("221 Bye");
    }

    String readLine() throws IOException {
        return in.readLine();
    }

    void reply(final String... lines) throws IOException {
        for (final String line : lines) {
            out.write(line);
            out.write("\r\n");
        }
        out.flush();
    }
}
