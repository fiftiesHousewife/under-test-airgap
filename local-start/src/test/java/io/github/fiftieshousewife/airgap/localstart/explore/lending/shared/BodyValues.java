package io.github.fiftieshousewife.airgap.localstart.explore.lending.shared;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// The values of a request's body as the small lending API reads them
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
public final class BodyValues {

    private static final Pattern NUMBER = Pattern.compile("\\d+");

    private BodyValues() {
    }

    // The request's body read as a JSON object; empty if it is none, as for text that isn't JSON, such as a single
    // value sent where the document gives the body as a string
    public static Map<?, ?> of(final HttpExchange exchange) throws IOException {
        final String text = new String(TestApplications.readAll(exchange.getRequestBody()), StandardCharsets.UTF_8);
        try {
            final Object parsed = text.isEmpty() ? null : JsonText.parse(text);
            return parsed instanceof Map ? (Map<?, ?>) parsed : Collections.emptyMap();
        } catch (IllegalArgumentException notJson) {
            return Collections.emptyMap();
        }
    }

    // The field's value as a whole number, whether sent as a number or as text, if it is one
    public static Optional<Long> wholeNumber(final Map<?, ?> body, final String field) {
        final Object value = body.get(field);
        if (value instanceof Number && new BigDecimal(value.toString()).stripTrailingZeros().scale() <= 0) {
            return Optional.of(((Number) value).longValue());
        }
        return NUMBER.matcher(String.valueOf(value)).matches() ? Optional.of(Long.parseLong(String.valueOf(value)))
                : Optional.empty();
    }
}
