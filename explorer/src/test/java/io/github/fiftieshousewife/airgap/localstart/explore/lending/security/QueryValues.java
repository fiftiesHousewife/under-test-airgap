package io.github.fiftieshousewife.airgap.localstart.explore.lending.security;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

// A parameter of a request's query, decoded; null if the query doesn't hold it
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class QueryValues {

    private QueryValues() {
    }

    static String of(final HttpExchange exchange, final String name) {
        final String prefix = name + "=";
        return Optional.ofNullable(exchange.getRequestURI().getRawQuery()).flatMap(query -> Arrays.stream(
                query.split("&")).filter(pair -> pair.startsWith(prefix)).map(pair -> decoded(pair.substring(
                prefix.length()))).findFirst()).orElse(null);
    }

    private static String decoded(final String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException unreadable) {
            return value;
        }
    }
}
