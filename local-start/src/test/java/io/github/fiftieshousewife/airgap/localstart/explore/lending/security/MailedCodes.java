package io.github.fiftieshousewife.airgap.localstart.explore.lending.security;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingMailer;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

// Two-factor codes, as an application's service makes them: a code of five characters for the user, held only in
// memory and mailed in a message's text with no link, for the delivery method it takes of the two it compares the
// name passed with, as SMS has no provider set up;
// and the code validated for an access token, stored and returned. Either failure is thrown here, in the service, as
// a 403 for a broken rule whose error names only the id
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Codes and delivery methods are ASCII, compared as an"
        + " application compares them")
final class MailedCodes implements Codes {

    private static final String SMS = "sms";
    private static final String EMAIL = "email";
    private static final String USER = "lender";
    private static final String CODES = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DROPPED = "DELETE FROM m_tfa_token WHERE token = ?";
    private static final String STORED = "INSERT INTO m_tfa_token (token, username) VALUES (?, ?)";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final LendingTables tables;
    private final LendingRecord record;
    private final AtomicReference<String> code = new AtomicReference<>();

    MailedCodes(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    @Override
    public Response requested(final String deliveryMethodName) throws IOException {
        if (SMS.equalsIgnoreCase(deliveryMethodName) || !EMAIL.equalsIgnoreCase(deliveryMethodName)) {
            throw new Response.Rejected(ruleBroken("The requested OTP delivery method is not supported"),
                    new IllegalArgumentException("Invalid delivery method"));
        }
        final StringBuilder made = new StringBuilder();
        RANDOM.ints(5, 0, CODES.length()).forEach(at -> made.append(CODES.charAt(at)));
        code.set(made.toString());
        LendingMailer.send(record.folder(), USER + "@example.invalid", Arrays.asList(
                "Subject: Two-factor authentication token", "", String.format(Locale.ROOT, "Hello %s.", USER),
                String.format(Locale.ROOT, "Your OTP login token is %s.", made)));
        return Response.ok(1);
    }

    @Override
    public Response validated(final String otpToken) throws IOException {
        final String made = code.get();
        if (made == null || !made.equalsIgnoreCase(otpToken)) {
            throw new Response.Rejected(ruleBroken("The provided one time token is invalid"),
                    new IllegalArgumentException("Invalid OTP token"));
        }
        code.set(null);
        return Response.json(200, Map.of("token", newToken(), "valid", true));
    }

    @Override
    public Response invalidated(final String accessToken) throws IOException {
        try {
            record.update(DROPPED, List.of(accessToken), tables.update(DROPPED, List.of(accessToken)));
        } catch (SQLException undropped) {
            throw new IOException(undropped);
        }
        return Response.json(200, Map.of("resourceIdentifier", accessToken));
    }

    // A new access token, stored for the user
    private String newToken() throws IOException {
        final String access = Long.toHexString(RANDOM.nextLong()) + Long.toHexString(RANDOM.nextLong());
        try {
            final long id = tables.insert("m_tfa_token", Map.<String, Object>of("token", access, "username", USER));
            record.insert(STORED, Arrays.<Object>asList(access, USER), id);
        } catch (SQLException unsaved) {
            throw new IOException(unsaved);
        }
        return access;
    }

    // A broken rule's 403, its error naming only the id, as one about the request as a whole does
    private static Response ruleBroken(final String message) {
        return Response.json(403, Map.of("errors", List.of(Map.of("parameterName", "id", "developerMessage",
                message))));
    }
}
