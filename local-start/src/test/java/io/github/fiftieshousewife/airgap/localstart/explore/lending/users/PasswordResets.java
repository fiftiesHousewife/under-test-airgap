package io.github.fiftieshousewife.airgap.localstart.explore.lending.users;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.servers.SmtpClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

// A password reset, as an application that mails a key held only in its memory: a forgotten password's request mails
// a link holding a key, through the mail server its local profile names, and the reset takes the key the link gives
// with a new password. A key it didn't make is a 400, thrown from the method that compares it with those it made
public final class PasswordResets {

    private static final String PROFILE = "application-local.properties";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final Map<String, String> keys = new ConcurrentHashMap<>();
    private final Path folder;

    private PasswordResets(final Path folder) {
        this.folder = folder;
    }

    // The two creates, by their paths: the request that mails the key, and the reset that takes it
    public static Map<String, Create> of(final LendingRecord record) {
        final PasswordResets resets = new PasswordResets(record.folder());
        return Map.of("/api/account/reset-password/init", resets::forgot, "/api/account/reset-password/finish",
                resets::reset);
    }

    Response forgot(final Map<?, ?> body) throws IOException {
        final Object email = body.get("email");
        if (email == null) {
            return Response.mandatory("email");
        }
        final String key = Long.toString(RANDOM.nextLong() >>> 1, 36);
        mail(String.valueOf(email), key);
        keys.put(key, String.valueOf(email));
        return Response.ok(1);
    }

    Response reset(final Map<?, ?> body) {
        final Object key = body.get("key");
        if (key == null || body.get("newPassword") == null) {
            return Response.mandatory(key == null ? "key" : "newPassword");
        }
        checked(String.valueOf(key));
        keys.remove(String.valueOf(key));
        return Response.ok(1);
    }

    private void checked(final String key) {
        if (!keys.containsKey(key)) {
            throw new Response.Rejected(Response.noneFound("No user was found for this reset key"),
                    new IllegalArgumentException("No user was found for this reset key"));
        }
    }

    private void mail(final String to, final String key) throws IOException {
        final Properties profile = new Properties();
        try (InputStream in = Files.newInputStream(folder.resolve(PROFILE))) {
            profile.load(in);
        } catch (IOException unread) {
            throw new Response.Rejected(Response.mailFailed(to), new IllegalStateException("No mail server is set",
                    unread));
        }
        SmtpClient.send(String.format(Locale.ROOT, "smtp://%s:%s", profile.getProperty("lending.mail.host"),
                profile.getProperty("lending.mail.port")), Arrays.asList("EHLO lending",
                "MAIL FROM:<lending@example.invalid>", String.format(Locale.ROOT, "RCPT TO:<%s>", to), "DATA",
                "Subject: Reset your password", "Content-Transfer-Encoding: quoted-printable", "",
                String.format(Locale.ROOT, "<a href=3D\"http://lending.example.invalid/account/reset/finish?key=3D%s=",
                        key), "&amp;lang=3Den\">Reset</a>", ".", "QUIT"));
    }
}
