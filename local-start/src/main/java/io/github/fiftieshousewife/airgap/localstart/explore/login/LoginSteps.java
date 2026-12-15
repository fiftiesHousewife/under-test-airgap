package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Value;

// The two requests of a login by a code the application sends out: the one that asked for the code and the one that
// sent it back for the token. A login again sends both, the second with the newest code of the first code's length,
// one not sent before, in place of the code it sent, as the application sends a new code each time
final class LoginSteps {

    private static final int WAITS = 50;
    private static final long WAIT_MILLIS = 100;
    private final Step asked;
    private final Step validated;
    private final Mailbox mailbox;
    private final Set<String> used = new HashSet<>();
    private String code;

    LoginSteps(final Step asked, final Step validated, final Mailbox mailbox) {
        this.asked = asked;
        this.validated = validated;
        this.mailbox = mailbox;
        this.code = validated.getBody().values().stream().filter(value -> mailbox.holdsCode(Collections
                .singleton(value))).findFirst().orElse("");
        used.add(code);
    }

    // The steps of the login whose validate request is given: it and the newest request before it that got a 2xx on
    // its path or the path above, as one asking for a code is; none if no such request was sent, or the one sending the
    // code back held none
    static Optional<LoginSteps> after(final Collection<Step> passedOldestFirst, final Step validated,
            final Mailbox mailbox) {
        final String route = validated.getRoute();
        final String parent = route.substring(0, Math.max(0, route.lastIndexOf('/')));
        final List<Step> newestFirst = new ArrayList<>(passedOldestFirst);
        Collections.reverse(newestFirst);
        return newestFirst.stream().filter(step -> !step.getRoute().equals(route)
                && (step.getRoute().equals(parent) || step.getRoute().startsWith(parent + "/"))).findFirst()
                .map(asked -> new LoginSteps(asked, validated, mailbox)).filter(LoginSteps::sentACode);
    }

    // Whether the request that sent the code back held one, without which a login again has nothing to replace
    private boolean sentACode() {
        return !code.isEmpty();
    }

    // The token a login again returned, if it returned one
    Optional<String> again(final CreatesRun.Sender sender) throws IOException {
        final int before = mailbox.count();
        sender.send(asked.getRoute(), asked.getBody(), asked.getRequest());
        final Optional<String> fresh = freshCode(before);
        if (!fresh.isPresent()) {
            return Optional.empty();
        }
        final TrySent sent = sender.send(validated.getRoute(), body(fresh.get()), request(fresh.get()));
        code = fresh.get();
        return sent.getStatus() / 100 == 2 ? LoginTexts.tokenIn(sent.getText()) : Optional.empty();
    }

    // The code of the code's length, not sent before, in the newest of the messages sent since the ask, waited for a
    // little, as an application may mail it after it responds: the newest before then holds an older code
    private Optional<String> freshCode(final int before) {
        for (int wait = 0; wait < WAITS; wait++) {
            final Optional<String> fresh = mailbox.count() <= before ? Optional.empty() : newestUnused();
            if (fresh.isPresent() || !pause()) {
                return fresh;
            }
        }
        return Optional.empty();
    }

    // The login as the generated tests replay it, the token sent in the headers and read from the response's field
    Optional<RecordedLogin> recorded(final LoginToken token) {
        return asked.getRequest() == null || validated.getRequest() == null ? Optional.empty()
                : Optional.of(RecordedLogin.builder().asked(asked.getRequest()).validated(validated.getRequest())
                        .code(code).headers(token.sentIn()).token(token.fieldName()).given(token.given()).build());
    }

    private Optional<String> newestUnused() {
        return mailbox.newestCodes().stream().filter(each -> each.length() == code.length() && used.add(each))
                .findFirst();
    }

    private Map<String, String> body(final String fresh) {
        final Map<String, String> body = new LinkedHashMap<>(validated.getBody());
        body.replaceAll((ignoredName, value) -> code.equals(value) ? fresh : value);
        return body;
    }

    private Sent request(final String fresh) throws MalformedURLException {
        final Sent sent = validated.getRequest();
        return sent == null ? null : sent.toBuilder().url(URI.create(sent.getUrl().toString().replace(code, fresh))
                .toURL())
                .body(sent.getBody() == null ? null : sent.getBody().replace(code, fresh)).build();
    }

    private static boolean pause() {
        try {
            Thread.sleep(WAIT_MILLIS);
            return true;
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    // A request a create's try sent, as the sender was given it
    @Value
    static class Step {
        String route;
        Map<String, String> body;
        Sent request;
    }
}
