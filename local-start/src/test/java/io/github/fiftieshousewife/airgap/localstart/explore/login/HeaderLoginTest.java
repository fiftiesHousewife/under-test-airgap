package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The creates that got no 2xx, once one was denied with a 403, run again once, with the filter's header set to the
// token a 2xx returned to a request that sent a code the application sent out, the login's own routes last; with no
// token, or none denied, the creates run once
class HeaderLoginTest {

    private static final String TOKEN = "3f9a0c77b2e14d6a9c";
    private static final String CODE = "X7K2Q";

    private static List<List<String>> rounds(final List<String> paths, final boolean returnsToken)
            throws IOException {
        return rounds(paths, returnsToken, CODE);
    }

    private static List<List<String>> rounds(final List<String> paths, final boolean returnsToken, final String sent)
            throws IOException {
        final Map<String, String> kept = new LinkedHashMap<>();
        final HeaderLogin login = new HeaderLogin(List.of("Authorization", "X-Token"),
                (name, value) -> !"Authorization".equals(name) && kept.putIfAbsent(name, value) == null,
                values -> values.contains(CODE));
        final List<List<String>> rounds = new ArrayList<>();
        login.after(paths.stream().map(HeaderLoginTest::post).collect(Collectors.toList()), creates -> {
            rounds.add(creates.stream().map(Operation::key).collect(Collectors.toList()));
            final CreatesRun.Sender sender = login.watching((route, ignoredBody, ignoredRequest) -> response(route,
                    kept.isEmpty(), returnsToken));
            for (final Operation create : creates) {
                sender.send(create.key(), Map.of("token", sent), null);
            }
            return Map.of();
        }, ignoredCreates -> { });
        rounds.add(new ArrayList<>(kept.values()));
        return rounds;
    }

    // The validate route returns the token, if it does; the others are denied until a header is kept
    private static TrySent response(final String route, final boolean noHeader, final boolean returnsToken) {
        final boolean denied = !route.contains("/validate") && noHeader;
        final boolean token = route.contains("validate") && returnsToken;
        return TrySent.builder().status(denied ? 403 : 200).lines("")
                .text(token ? "{\"token\":\"" + TOKEN + "\"}" : "{}").build();
    }

    private static Operation post(final String path) {
        try {
            return Operation.builder().method("POST").url(URI.create("http://localhost" + path).toURL()).build();
        } catch (MalformedURLException unread) {
            throw new IllegalArgumentException(unread);
        }
    }

    @Test
    void runsTheDeniedCreatesAgainWithTheTokenInTheFiltersHeader() throws IOException {
        assertAll(
                () -> assertThat(rounds(List.of("/validate", "/clients"), true)).containsExactly(
                        List.of("POST /validate", "POST /clients"), List.of("POST /clients"), List.of(),
                        List.of(TOKEN)),
                () -> assertThat(rounds(List.of("/validate", "/clients"), false)).containsExactly(
                        List.of("POST /validate", "POST /clients"), List.of()));
    }

    @Test
    void runsTheLoginsOwnRoutesAgainLastAsOneMayEndTheLogin() throws IOException {
        assertThat(rounds(List.of("/twofactor/validate", "/twofactor/invalidate", "/clients"), true)).containsExactly(
                List.of("POST /twofactor/validate", "POST /twofactor/invalidate", "POST /clients"),
                List.of("POST /clients"), List.of("POST /twofactor/invalidate"), List.of(TOKEN));
    }

    // A token returned to a request that sent no code the application sent out, as a login by password's key, is not
    // the login's
    @Test
    void takesNoTokenFromARequestThatSentNoCode() throws IOException {
        assertThat(rounds(List.of("/validate", "/clients"), true, "a value of its own")).containsExactly(
                List.of("POST /validate", "POST /clients"), List.of());
    }

    // The path every create shares, as /api, is no login's own, though a read under it shares less with a create
    @Test
    void takesNoPathAllTheCreatesShareForTheLoginsOwn() {
        assertThat(LoginTexts.sharedPath(List.of("POST /api/verify", "POST /api/clients", "POST /api/loans")))
                .isEqualTo("POST /api");
    }
}
