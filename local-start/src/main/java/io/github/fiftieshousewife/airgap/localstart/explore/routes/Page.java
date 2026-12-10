package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.Answer;
import java.net.URL;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

// What one request got back: the address it ended at, after any redirect, its status, and its body as text; and, for a
// server error the agent kept an exception for, the exception and its cause, and the errors a 400 would have held for
// the cause, if the explorer can act on it (see ServerFaults), which the corrections read in place of the body
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Page {
    private static final int CLIENT_ERROR = 400;
    private static final int KEPT = 4_000;
    private static final Pattern SPACES = Pattern.compile("\\s+");

    URL url;
    int status;
    String body;
    String thrown;
    String errors;

    public Page(final URL url, final int status, final String body) {
        this(url, status, body, "", "");
    }

    // This page, with the exception its request met, shown, and the errors it reads as
    public Page threw(final String shown, final String readAs) {
        return new Page(url, status, body, shown, readAs);
    }

    // The status the corrections read: 400 for a server error read as one
    int correctedAs() {
        return errors.isEmpty() ? status : CLIENT_ERROR;
    }

    // Whether the corrections read it as a 400
    boolean isRejection() {
        return correctedAs() == CLIENT_ERROR;
    }

    // The body the corrections read: the errors a server error reads as, if any
    String errorText() {
        return errors.isEmpty() ? body : errors;
    }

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
