package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// An application with two-factor login, and the mailbox its codes go to: a code mailed on each ask, shown in the
// mailbox only once it has been read once more, as an application that mails after it responds; a new token for the
// newest code; a login ended by invalidate; every other route denied without the current token, /admin denied with it
// too, and /rules responding 403 for a rule the request breaks, in a body shaped otherwise; any request sending a token
// that isn't the current one, the two-factor routes' too, gets a 401 shaped otherwise than the other denials
final class TwoFactorApplication implements Mailbox {

    private static final int DENIED = 403;
    private static final String NOTHING = "{}";
    private static final String FORBIDDEN = "{\"status\":403,\"error\":\"Forbidden\"}";
    private static final String UNAUTHORIZED = "{\"developerMessage\":\"Invalid authentication details were passed\","
            + "\"httpStatusCode\":\"401\"}";
    private final List<String> mailed = new ArrayList<>();
    private final List<String> codes = new ArrayList<>();
    private final Map<String, List<Integer>> byRoute = new LinkedHashMap<>();
    private String current;
    private int tokens;
    private boolean anyValue;

    TrySent respond(final String route, final Map<String, String> body, final String header) {
        final TrySent response = header == null || isCurrent(header) ? routed(route, body, header)
                : sent(401, UNAUTHORIZED);
        byRoute.computeIfAbsent(route, ignored -> new ArrayList<>()).add(response.getStatus());
        return response;
    }

    private TrySent routed(final String route, final Map<String, String> body, final String header) {
        if (route.endsWith("/twofactor")) {
            mailed.add(String.format(Locale.ROOT, "K%04d", codes.size() + mailed.size() + 1));
            return sent(200, NOTHING);
        }
        if (route.endsWith("/rules")) {
            return sent(DENIED, "{\"errors\":[{\"message\":\"a rule\"}]}");
        }
        return route.endsWith("/validate") ? validated(body.get("token")) : guarded(route, header);
    }

    void validatesAnyValue() {
        anyValue = true;
    }

    // The newest code the application made, mailed or not
    String newestCode() {
        final List<String> all = new ArrayList<>(codes);
        all.addAll(mailed);
        return all.isEmpty() ? "" : all.get(all.size() - 1);
    }

    List<Integer> statuses(final String route) {
        return byRoute.getOrDefault(route, List.of());
    }

    String token() {
        return current;
    }

    int codesSent() {
        return codes.size() + mailed.size();
    }

    @Override
    public boolean holdsCode(final Collection<String> values) {
        count();
        return values.stream().anyMatch(codes::contains);
    }

    @Override
    public int count() {
        final int shown = codes.size();
        codes.addAll(mailed);
        mailed.clear();
        return shown;
    }

    @Override
    public List<String> newestCodes() {
        return codes.isEmpty() ? List.of() : List.of(codes.get(codes.size() - 1));
    }

    private TrySent validated(final String code) {
        if (!anyValue && !newestCode().equals(code)) {
            return sent(DENIED, NOTHING);
        }
        tokens++;
        current = String.format(Locale.ROOT, "3f9a0c77b2e14d6a9c%02d", tokens);
        return sent(200, "{\"token\":\"" + current + "\"}");
    }

    // Denied without the current token, and /admin with it too; invalidate ends the login
    private TrySent guarded(final String route, final String header) {
        final boolean allowed = isCurrent(header) && !route.endsWith("/admin");
        if (allowed && route.endsWith("/invalidate")) {
            current = null;
        }
        return allowed ? sent(200, NOTHING) : sent(DENIED, FORBIDDEN);
    }

    private boolean isCurrent(final String header) {
        return current != null && current.equals(header);
    }

    private static TrySent sent(final int status, final String text) {
        return TrySent.builder().status(status).lines("").text(text).build();
    }
}
