package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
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

// A create denied with a 403 runs again once, with the filter's header set to the token a 2xx returned; with no token,
// or none denied, the creates run once
class HeaderLoginTest {

    private static final String TOKEN = "3f9a0c77b2e14d6a9c";

    private static List<List<String>> rounds(final boolean returnsToken) throws IOException {
        final Map<String, String> kept = new LinkedHashMap<>();
        final HeaderLogin login = new HeaderLogin(List.of("Authorization", "X-Token"),
                (name, value) -> !"Authorization".equals(name) && kept.putIfAbsent(name, value) == null);
        final List<List<String>> rounds = new ArrayList<>();
        login.after(List.of(post("/validate"), post("/clients")), creates -> {
            rounds.add(creates.stream().map(Operation::key).collect(Collectors.toList()));
            final CreatesRun.Sender sender = login.watching((route, ignoredBody, ignoredRequest) -> response(route,
                    kept.isEmpty(), returnsToken));
            sender.send("POST /validate", Map.of(), null);
            sender.send("POST /clients", Map.of(), null);
            return Map.of("POST /clients", Next.made("m_client"));
        });
        rounds.add(new ArrayList<>(kept.values()));
        return rounds;
    }

    // The validate route returns the token, if it does; the clients route is denied until a header is kept
    private static TrySent response(final String route, final boolean noHeader, final boolean returnsToken) {
        final boolean denied = route.contains("clients") && noHeader;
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
                () -> assertThat(rounds(true)).containsExactly(List.of("POST /validate", "POST /clients"),
                        List.of("POST /clients"), List.of(TOKEN)),
                () -> assertThat(rounds(false)).containsExactly(List.of("POST /validate", "POST /clients"),
                        List.of()));
    }
}
