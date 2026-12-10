package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.Answer;
import java.net.URL;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.Value;

// What one request got back: the address it ended at, after any redirect, its status, and its body as text.
@Value
public class Page {
    private static final int CLIENT_ERROR = 400;
    private static final int KEPT = 4_000;
    private static final Pattern SPACES = Pattern.compile("\\s+");

    URL url;
    int status;
    String body;

    // The status and body, as a route's OptionalCheck reads them
    Answer answer() {
        return Answer.of(status, body == null ? "" : body);
    }

    boolean isJson() {
        final String text = body.trim();
        return text.startsWith("{") || text.startsWith("[");
    }

    // For a 4xx or 5xx, the start of the body on one line, up to 4,000 characters, which says why: an API's often names
    // each field it refused, after a message for all of them
    public Optional<String> refusal() {
        if (status < CLIENT_ERROR || body == null) {
            return Optional.empty();
        }
        final String text = SPACES.matcher(body).replaceAll(" ").trim();
        return Optional.of(text.length() > KEPT ? text.substring(0, KEPT) : text);
    }
}
