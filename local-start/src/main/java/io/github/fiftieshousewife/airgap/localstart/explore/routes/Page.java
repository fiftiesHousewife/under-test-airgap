package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.Answer;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;
import lombok.With;

// What one request got back: the address it ended at, after any redirect, its status, and its body as text; and, for a
// server error the agent kept an exception for, the exception and its cause, and the errors a 400 would have held for
// the cause, if the explorer can act on it (see ServerFaults), which the corrections read in place of the body; and
// whether the request ran any SQL, as a 404 that ran none is from an address the application doesn't serve; and
// whether a response on the way set a cookie; and the id it was sent with, by which the agent keeps what it met
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Page {
    private static final int CLIENT_ERROR = 400;
    private static final int NOT_FOUND = 404;
    private static final int KEPT = 4_000;
    private static final Pattern SPACES = Pattern.compile("\\s+");

    URL url;
    int status;
    String body;
    String thrown;
    String errors;
    @Getter(AccessLevel.PACKAGE) boolean sqlRan;
    boolean handled;
    boolean cookieSet;
    @With String requestId;

    public Page(final URL url, final int status, final String body) {
        this(url, status, body, "", "", true, false, false, "");
    }

    // This page, with the exception its request met, shown, and the errors it reads as
    public Page threw(final String shown, final String readAs) {
        return new Page(url, status, body, shown, readAs, sqlRan, handled, cookieSet, requestId);
    }

    public Page withSqlRan(final boolean ran) {
        return new Page(url, status, body, thrown, errors, ran, handled, cookieSet, requestId);
    }

    // This page, its request having met an exception the agent kept, so the application handled it
    public Page metAnException() {
        return new Page(url, status, body, thrown, errors, sqlRan, true, cookieSet, requestId);
    }

    // This page, a cookie having been set on the way to it, as a sign-in sets the session's
    public Page withCookieSet(final boolean set) {
        return new Page(url, status, body, thrown, errors, sqlRan, handled, cookieSet || set, requestId);
    }

    // A 404 whose request ran no SQL and met no exception: the application has no handler at the address, whatever
    // the values, as a framework responds; an application's own "not found" runs a query or throws
    boolean isUnserved() {
        return status == NOT_FOUND && !sqlRan && !handled;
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
    // each field it refused, after a message for all of them; for any other status, a JSON body, which holds the id of
    // a row made, a page's HTML being left out
    public Optional<String> logged() {
        if (body == null || status < CLIENT_ERROR && !isJson()) {
            return Optional.empty();
        }
        final String text = SPACES.matcher(body).replaceAll(" ").trim();
        return Optional.of(text.length() > KEPT ? text.substring(0, KEPT) : text);
    }

    // What the explore log keeps of the page: its response (see logged) and the exception its request met, if any
    public Map<String, String> shown() {
        final Map<String, String> shown = new LinkedHashMap<>();
        if (!requestId.isEmpty()) {
            shown.put("request_id", requestId);
        }
        logged().ifPresent(text -> shown.put("response", text));
        if (!thrown.isEmpty()) {
            shown.put("thrown", thrown);
        }
        return shown;
    }
}
