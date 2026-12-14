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
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

// Two-factor codes, as an application's service makes them: a code of five characters for the user, held only in
// memory and mailed in a message's text with no link, for the one delivery method it compares the name passed with;
// and the code validated for an access token, stored and returned. Either failure is thrown here, in the service
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Codes and delivery methods are ASCII, compared as an"
        + " application compares them")
final class MailedCodes implements Codes {

    private static final String EMAIL = "email";
    private static final String USER = "lender";
    private static final String CODES = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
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
        if (!EMAIL.equalsIgnoreCase(deliveryMethodName)) {
            throw new Response.Rejected(Response.unsupportedValue("deliveryMethod", deliveryMethodName),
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
            throw new Response.Rejected(Response.noneFound("Invalid OTP token"),
                    new IllegalArgumentException("Invalid OTP token"));
        }
        code.set(null);
        return Response.json(200, Map.of("token", newToken(), "valid", true));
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
}
