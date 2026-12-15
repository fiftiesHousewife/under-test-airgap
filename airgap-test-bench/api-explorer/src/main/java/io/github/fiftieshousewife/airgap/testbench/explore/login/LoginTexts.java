package io.github.fiftieshousewife.airgap.testbench.explore.login;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.AbstractMap;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;

// The texts a header login reads: a token in a response, and the path the creates share
final class LoginTexts {

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9._~+/=-]{16,}");
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    private LoginTexts() {
    }

    static Optional<String> tokenIn(final String body) {
        return tokenField(body).map(Map.Entry::getValue);
    }

    // The name of the field of a JSON object the token is in, "" if none
    static String tokenNameIn(final String body) {
        return tokenField(body).map(Map.Entry::getKey).orElse("");
    }

    private static Optional<Map.Entry<String, String>> tokenField(final String body) {
        try {
            final Object parsed = JsonText.parse(body);
            return parsed instanceof Map ? ((Map<?, ?>) parsed).entrySet().stream()
                    .filter(each -> each.getValue() instanceof String && TOKEN.matcher((String) each.getValue())
                            .matches())
                    .map(each -> (Map.Entry<String, String>) new AbstractMap.SimpleImmutableEntry<>(
                            String.valueOf(each.getKey()), (String) each.getValue())).findFirst()
                    : Optional.empty();
        } catch (IllegalArgumentException notJson) {
            return Optional.empty();
        }
    }

    // A response's shape: a JSON object's names, in order, else its text without digits, as a time or an id in it
    // differs from one denial to the next
    static String shapeOf(final String body) {
        final String text = body == null ? "" : body;
        try {
            final Object parsed = JsonText.parse(text);
            return parsed instanceof Map ? new TreeSet<>(((Map<?, ?>) parsed).keySet()).toString()
                    : DIGITS.matcher(text).replaceAll("");
        } catch (IllegalArgumentException notJson) {
            return DIGITS.matcher(text).replaceAll("");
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
