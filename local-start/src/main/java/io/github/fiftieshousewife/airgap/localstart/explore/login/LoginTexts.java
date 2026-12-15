package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// The texts a header login reads: a token in a response, and the path the creates share
final class LoginTexts {

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9._~+/=-]{16,}");

    private LoginTexts() {
    }

    static Optional<String> tokenIn(final String body) {
        try {
            final Object parsed = JsonText.parse(body);
            return parsed instanceof Map ? ((Map<?, ?>) parsed).values().stream().filter(String.class::isInstance)
                    .map(String.class::cast).filter(text -> TOKEN.matcher(text).matches()).findFirst()
                    : Optional.empty();
        } catch (IllegalArgumentException notJson) {
            return Optional.empty();
        }
    }

    // The path every create shares, cut back to its last slash, as POST /api of POST /api/loans and POST /api/clients
    static String sharedPath(final List<String> creates) {
        final String common = creates.stream().reduce(LoginTexts::common).orElse("");
        return common.substring(0, Math.max(0, common.lastIndexOf('/')));
    }

    private static String common(final String one, final String other) {
        int at = 0;
        while (at < Math.min(one.length(), other.length()) && one.charAt(at) == other.charAt(at)) {
            at++;
        }
        return one.substring(0, at);
    }
}
