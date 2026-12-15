package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A login again that gets no token sends the one before, as a run left with none would be denied everywhere; one
// that gets a token sends it
class LoginTokenTest {

    private static LoginToken loggedIn(final Map<String, String> sent) {
        final LoginToken token = new LoginToken(List.of("X-Token"), (header, value) -> {
            if (value == null) {
                sent.remove(header);
            } else {
                sent.put(header, value);
            }
            return true;
        });
        token.took("first");
        token.dropped();
        return token;
    }

    @Test
    void sendsTheTokenBeforeWhenALoginAgainGetsNone() {
        final Map<String, String> sent = new HashMap<>();
        final boolean renewed = loggedIn(sent).renewed(Optional.empty());
        assertAll(
                () -> assertThat(renewed).isFalse(),
                () -> assertThat(sent).containsEntry("X-Token", "first"));
    }

    @Test
    void sendsTheTokenALoginAgainGets() {
        final Map<String, String> sent = new HashMap<>();
        final boolean renewed = loggedIn(sent).renewed(Optional.of("second"));
        assertAll(
                () -> assertThat(renewed).isTrue(),
                () -> assertThat(sent).containsEntry("X-Token", "second"));
    }
}
