package io.github.fiftieshousewife.airgap.localstart.explore.lending.shared;

import io.github.fiftieshousewife.airgap.localstart.servers.mail.SmtpClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

// Mail the small lending API sends, through the mail server its local profile names, as an application reads its mail
// server from its settings; with none set, the request fails as one whose mail server can't be reached
public final class LendingMailer {

    private static final String PROFILE = "application-local.properties";

    private LendingMailer() {
    }

    // Sends the message, its headers and body as lines, to the address
    public static void send(final Path folder, final String to, final List<String> message) throws IOException {
        final Properties profile = new Properties();
        try (InputStream in = Files.newInputStream(folder.resolve(PROFILE))) {
            profile.load(in);
        } catch (IOException unread) {
            throw new Response.Rejected(Response.mailFailed(to), new IllegalStateException("No mail server is set",
                    unread));
        }
        final List<String> lines = new ArrayList<>(Arrays.asList("EHLO lending",
                "MAIL FROM:<lending@example.invalid>", String.format(Locale.ROOT, "RCPT TO:<%s>", to), "DATA"));
        lines.addAll(message);
        lines.addAll(Arrays.asList(".", "QUIT"));
        SmtpClient.send(String.format(Locale.ROOT, "smtp://%s:%s", profile.getProperty("lending.mail.host"),
                profile.getProperty("lending.mail.port")), lines);
    }
}
