package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

// The SMTP commands a mail stand-in answers: those that take an argument, and those that take none. A login is taken
// whatever its user and password, and neither is kept
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "SMTP's commands are ASCII")
final class SmtpCommands {

    private static final String OK = "250 OK";
    private static final Map<String, Taking> TAKING = new HashMap<>();
    private static final Map<String, Bare> BARE = new HashMap<>();

    static {
        TAKING.put("AUTH", SmtpCommands::login);
        TAKING.put("MAIL", SmtpSession::mailFrom);
        TAKING.put("RCPT", SmtpSession::recipient);
        BARE.put("EHLO", SmtpSession::hello);
        BARE.put("HELO", session -> session.reply("250 airgap"));
        BARE.put("STARTTLS", SmtpSession::startTls);
        BARE.put("DATA", SmtpSession::data);
        BARE.put("RSET", session -> {
            session.reset();
            session.reply(OK);
        });
        BARE.put("NOOP", session -> session.reply(OK));
        BARE.put("QUIT", SmtpSession::quit);
    }

    private SmtpCommands() {
    }

    // Answers the command, its verb in any case, with 502 for one not known
    static void answer(final SmtpSession session, final String verb, final String argument) throws IOException {
        if (TAKING.containsKey(verb)) {
            TAKING.get(verb).run(session, argument);
        } else if (BARE.containsKey(verb)) {
            BARE.get(verb).run(session);
        } else {
            session.reply("502 Command not implemented");
        }
    }

    static String okReply() {
        return OK;
    }

    // AUTH PLAIN with or without its credentials on the line, or AUTH LOGIN's two questions
    private static void login(final SmtpSession session, final String argument) throws IOException {
        final String[] parts = argument.split(" ", 2);
        if ("LOGIN".equalsIgnoreCase(parts[0])) {
            session.reply("334 VXNlcm5hbWU6");
            session.readLine();
            session.reply("334 UGFzc3dvcmQ6");
            session.readLine();
        } else if (parts.length < 2) {
            session.reply("334 ");
            session.readLine();
        }
        session.reply("235 Authentication successful");
    }

    @FunctionalInterface
    private interface Taking {
        void run(SmtpSession session, String argument) throws IOException;
    }

    @FunctionalInterface
    private interface Bare {
        void run(SmtpSession session) throws IOException;
    }
}
