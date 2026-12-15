package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A two-factor login found while the creates run: its token sent from the moment it is returned, a login again after a
// request that ends it, and the creates denied before it run again once all have run
class HeaderLoginTest {

    private static final String HEADER = "X-Token";

    private final TwoFactorApplication application = new TwoFactorApplication();
    private final Map<String, String> kept = new LinkedHashMap<>();
    private final HeaderLogin login = new HeaderLogin(List.of("Authorization", HEADER), this::keep, application);

    // The explorer sends Authorization already; any other header is set, in place of one set before, or no longer
    // sent if set to null
    private boolean keep(final String name, final String value) {
        if ("Authorization".equals(name)) {
            return false;
        }
        if (value == null) {
            kept.remove(name);
        } else {
            kept.put(name, value);
        }
        return true;
    }

    private List<List<String>> rounds(final String... paths) throws IOException {
        final List<List<String>> rounds = new ArrayList<>();
        final CreatesRun.Sender sender = login.watching((route, body, ignoredRequest) -> application.respond(route,
                body, kept.get(HEADER)));
        login.after(List.of(paths).stream().map(HeaderLoginTest::post).collect(Collectors.toList()), creates -> {
            rounds.add(creates.stream().map(Operation::key).collect(Collectors.toList()));
            for (final Operation create : creates) {
                final Map<String, String> body = create.key().endsWith("/validate")
                        ? Map.of("token", application.newestCode()) : Map.of();
                sender.send(create.key(), body, request(create.key(), body));
            }
            return Map.of();
        }, ignoredCreates -> { });
        return rounds;
    }

    private static Operation post(final String path) {
        try {
            return Operation.builder().method("POST").url(URI.create("http://localhost" + path).toURL()).build();
        } catch (MalformedURLException unread) {
            throw new IllegalArgumentException(unread);
        }
    }

    private static Sent request(final String route, final Map<String, String> body) {
        try {
            return Sent.builder().method("POST").url(URI.create("http://localhost" + route.substring(5) + "?token="
                    + body.getOrDefault("token", "")).toURL()).headers(Map.of()).body("").build();
        } catch (MalformedURLException unread) {
            throw new IllegalArgumentException(unread);
        }
    }

    @Test
    void sendsTheTokenFromTheMomentItIsReturned() throws IOException {
        assertAll(
                () -> assertThat(rounds("/twofactor", "/twofactor/validate", "/clients")).containsExactly(
                        List.of("POST /twofactor", "POST /twofactor/validate", "POST /clients")),
                () -> assertThat(application.statuses("POST /clients")).containsExactly(200));
    }

    // The code is mailed after the application responds, so the newest message before then holds an older code
    @Test
    void logsInAgainWithTheCodeMailedAfterTheAskOnceARequestEndsTheLogin() throws IOException {
        rounds("/loans", "/twofactor", "/twofactor/validate", "/twofactor/invalidate", "/clients");
        assertAll(
                () -> assertThat(application.statuses("POST /clients")).containsExactly(401, 200),
                () -> assertThat(kept).containsEntry(HEADER, application.token()),
                () -> assertThat(application.codesSent()).isEqualTo(2));
    }

    @Test
    void runsTheCreatesDeniedBeforeTheTokenAgainOnceAllHaveRun() throws IOException {
        assertThat(rounds("/clients", "/twofactor", "/twofactor/validate")).containsExactly(
                List.of("POST /clients", "POST /twofactor", "POST /twofactor/validate"), List.of("POST /clients"),
                List.of());
    }

    @Test
    void logsInAgainOnceOnlyForARouteDeniedWithAFreshToken() throws IOException {
        rounds("/twofactor", "/twofactor/validate", "/admin", "/admin");
        assertThat(application.codesSent()).isEqualTo(2);
    }

    @Test
    void logsInAgainOnlyOnADenialShapedAsTheLoginsWas() throws IOException {
        rounds("/loans", "/clients", "/rules", "/twofactor", "/twofactor/validate", "/rules", "/admin");
        assertThat(application.codesSent()).isEqualTo(2);
    }

    // A token returned to a request that sent no code the application sent out, as a login by password's key, is not
    // the login's
    @Test
    void takesNoTokenFromARequestThatSentNoCode() throws IOException {
        application.validatesAnyValue();
        final List<List<String>> rounds = rounds("/clients", "/validate");
        assertAll(
                () -> assertThat(rounds).hasSize(1),
                () -> assertThat(kept).isEmpty());
    }

    // The path every create shares, as /api, is no login's own, though a read under it shares less with a create
    @Test
    void takesNoPathAllTheCreatesShareForTheLoginsOwn() {
        assertThat(LoginTexts.sharedPath(List.of("POST /api/verify", "POST /api/clients", "POST /api/loans")))
                .isEqualTo("POST /api");
    }

    // The login's own path is the one its token came from, unless every create shares it
    @Test
    void takesThePathTheTokenCameFromAsTheLoginsOwn() {
        final List<Operation> creates = List.of(post("/api/clients"), post("/api/loans"));
        assertAll(
                () -> assertThat(Rerun.ownPath("POST /api/twofactor/validate", creates)).contains("/api/twofactor"),
                () -> assertThat(Rerun.ownPath("POST /api/authentication", creates)).isEmpty(),
                () -> assertThat(Rerun.ownPath("", creates)).isEmpty());
    }
}
