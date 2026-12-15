package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

// Whether a bound value is a common hash of a parameter's text, in hex or Base64, as an application that keeps a value
// hashed binds it; only to recognise the value, never to protect anything
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Hex is compared to recognise a value, not to trust it")
final class Hashes {

    private static final List<String> ALGORITHMS = Arrays.asList("MD5", "SHA-1", "SHA-256");

    private Hashes() {
    }

    static boolean isHashOf(final String sent, final String bound) {
        return ALGORITHMS.stream().map(algorithm -> digest(algorithm, sent))
                .anyMatch(hash -> hex(hash).equalsIgnoreCase(bound)
                        || Base64.getEncoder().encodeToString(hash).equals(bound));
    }

    private static byte[] digest(final String algorithm, final String sent) {
        try {
            return MessageDigest.getInstance(algorithm).digest(sent.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException never) {
            throw new IllegalStateException(never);
        }
    }

    private static String hex(final byte[] hash) {
        final StringBuilder hex = new StringBuilder();
        for (final byte each : hash) {
            hex.append(String.format(Locale.ROOT, "%02x", each));
        }
        return hex.toString();
    }
}
