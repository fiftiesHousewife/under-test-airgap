package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// One SMTP conversation with a mail stand-in, each command answered as a server that takes every message would. A
// login is taken whatever its user and password, and neither is kept. STARTTLS isn't offered, so a client that
// requires it ends the conversation with no message, which the mail log shows.
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "SMTP's commands are ASCII")
final class SmtpSession {

    private static final String OK = "250 OK";
    private static final Map<String, Command> TAKING = new HashMap<>();
    private static final Map<String, Bare> BARE = new HashMap<>();

    private final BufferedReader in;
    private final Writer out;
    private final MailLog log;
    private final List<String> to = new ArrayList<>();
    private String from = "";
    private boolean open = true;

    static {
        TAKING.put("AUTH", SmtpSession::login);
        TAKING.put("MAIL", SmtpSession::mailFrom);
        TAKING.put("RCPT", SmtpSession::recipient);
        BARE.put("EHLO", session -> session.reply("250-airgap", "250-AUTH PLAIN LOGIN", "250 8BITMIME"));
        BARE.put("HELO", session -> session.reply("250 airgap"));
        BARE.put("DATA", SmtpSession::data);
        BARE.put("RSET", SmtpSession::reset);
        BARE.put("NOOP", session -> session.reply(OK));
        BARE.put("QUIT", SmtpSession::quit);
    }

    private SmtpSession(final BufferedReader in, final Writer out, final MailLog log) {
        this.in = in;
        this.out = out;
        this.log = log;
    }

    // Holds the conversation on the connection until the client quits or leaves
    static void over(final Socket connection, final MailLog log) {
        try (Socket closing = connection;
                BufferedReader in = new BufferedReader(new InputStreamReader(closing.getInputStream(),
                        StandardCharsets.UTF_8));
                Writer out = new OutputStreamWriter(closing.getOutputStream(), StandardCharsets.UTF_8)) {
            new SmtpSession(in, out, log).run();
        } catch (IOException left) {
            // The client closed the connection: the conversation is over
        }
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
        final String verb = (space < 0 ? line : line.substring(0, space)).toUpperCase(Locale.ROOT);
        if (TAKING.containsKey(verb)) {
            TAKING.get(verb).run(this, space < 0 ? "" : line.substring(space + 1).trim());
        } else if (BARE.containsKey(verb)) {
            BARE.get(verb).run(this);
        } else {
            reply("502 Command not implemented");
        }
    }

    // AUTH PLAIN with or without its credentials on the line, or AUTH LOGIN's two questions
    private static void login(final SmtpSession session, final String argument) throws IOException {
        final String[] parts = argument.split(" ", 2);
        if ("LOGIN".equalsIgnoreCase(parts[0])) {
            session.reply("334 VXNlcm5hbWU6");
            session.in.readLine();
            session.reply("334 UGFzc3dvcmQ6");
            session.in.readLine();
        } else if (parts.length < 2) {
            session.reply("334 ");
            session.in.readLine();
        }
        session.reply("235 Authentication successful");
    }

    private void mailFrom(final String argument) throws IOException {
        from = MailAddress.of(argument);
        to.clear();
        reply(OK);
    }

    private void recipient(final String argument) throws IOException {
        to.add(MailAddress.of(argument));
        reply(OK);
    }

    private void data() throws IOException {
        reply("354 End data with <CR><LF>.<CR><LF>");
        final StringBuilder message = new StringBuilder();
        for (String line = in.readLine(); line != null && !".".equals(line); line = in.readLine()) {
            message.append(MailText.unstuffed(line)).append('\n');
        }
        log.note(from, new ArrayList<>(to), message.toString());
        reset();
    }

    private void reset() throws IOException {
        from = "";
        to.clear();
        reply(OK);
    }

    private void quit() throws IOException {
        open = false;
        reply("221 Bye");
    }

    private void reply(final String... lines) throws IOException {
        for (final String line : lines) {
            out.write(line);
            out.write("\r\n");
        }
        out.flush();
    }

    @FunctionalInterface
    private interface Command {
        void run(SmtpSession session, String argument) throws IOException;
    }

    @FunctionalInterface
    private interface Bare {
        void run(SmtpSession session) throws IOException;
    }
}
