package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The code the explorer sent back and the tokens the application gave it, in the requests a test sends, as the values
// the test's own login gets when it runs; a value alike elsewhere, or a word of another length, stays as sent
class LoginValuesTest {

    private static final String TOKEN = "09c739bd83ab4bd6805233408b9bbd2a";
    private static final Map<String, Object> LOGIN = Map.of(
            "validated", Map.of("method", "POST", "address", "/api/twofactor/validate?token={code}",
                    "content_type", "application/json", "body", "{}"),
            "code_length", 5, "tokens_given", List.of(TOKEN));

    private static Map<String, Object> sent(final String address, final String body) {
        return Map.of("method", "POST", "request", Map.of("address", address, "content_type", "application/json",
                "body", body));
    }

    private static List<String> requests(final List<?> behaviours) {
        return behaviours.stream().map(each -> (Map<?, ?>) ((Map<?, ?>) each).get("request"))
                .map(request -> request.get("address") + " " + request.get("body")).collect(Collectors.toList());
    }

    @Test
    void sendsTheCodeAndTheTokensOfTheTestsOwnLogin() {
        final List<?> behaviours = List.of(sent("/api/twofactor/validate?token=UYURM", "{}"),
                sent("/api/twofactor/invalidate", "{\"token\":\"" + TOKEN + "\"}"),
                sent("/api/clients?name=UYURM", "{}"), sent("/api/twofactor/validate?token=UYURM2", "{}"),
                Map.of("method", "GET", "address", "/api/offices"));
        final List<?> replaced = LoginValues.in(behaviours, LOGIN);
        assertAll(
                () -> assertThat(requests(replaced.subList(0, 4))).containsExactly(
                        "/api/twofactor/validate?token={login.code} {}",
                        "/api/twofactor/invalidate {\"token\":\"{login.token}\"}",
                        "/api/clients?name=UYURM {}", "/api/twofactor/validate?token=UYURM2 {}"),
                () -> assertThat(replaced.get(4)).isEqualTo(behaviours.get(4)),
                () -> assertThat(LoginValues.in(behaviours, Map.of())).isSameAs(behaviours),
                () -> assertThat(Tokens.of("?token={login.code}&t={login.token}", "").toString())
                        .isEqualTo("\"?token=\" + loginCode() + \"&t=\" + loginToken()"));
    }
}
