package io.github.fiftieshousewife.airgap.agentapi.text;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Whether a column's or a statement's text names a secret, so that its values are never written: a password, a
 * passphrase, a token, a salt, a credential, a private or API key, or a column named pass alone or as the last part
 * of its name, such as user_pass.
 */
public final class SecretNames {

    private static final List<String> WORDS = Arrays.asList("passw", "passphrase", "pwd", "secret", "token", "salt",
            "credential", "private_key", "privatekey", "api_key", "apikey");
    private static final Pattern PASS = Pattern.compile("(?<![a-z])pass(?![a-z])|_pass(?![a-z])");

    private SecretNames() {
    }

    /**
     * Whether the text names a secret.
     *
     * @param text a column's name or label, or a statement's SQL; null names none
     * @return true if any word for a secret is in it, in any case
     */
    public static boolean named(final String text) {
        final String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
        return WORDS.stream().anyMatch(lower::contains) || PASS.matcher(lower).find();
    }
}
