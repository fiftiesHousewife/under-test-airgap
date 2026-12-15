package io.github.fiftieshousewife.airgap.localstart.explore.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import org.junit.jupiter.api.Test;

// A denial once the token is sent is the login's: a 401 whatever its body, as HTTP says no valid login was sent, and
// a 403 only of the shape most denials before the token had, as an application's own 403 for a rule has another
class LoginDenialsTest {

    private static final String FORBIDDEN = "{\"timestamp\":\"2026-12-15T11:30:22Z\",\"status\":403,"
            + "\"error\":\"Forbidden\",\"path\":\"/api/loans\"}";
    private static final String RULE = "{\"developerMessage\":\"Charge and product must have the same currency\"}";
    private static final String UNAUTHORISED = "{\"developerMessage\":\"Invalid authentication details were passed\"}";

    @Test
    void takesA401OfAnyShapeAndA403OnlyOfTheShapeBeforeTheToken() {
        final LoginDenials denials = new LoginDenials();
        denials.before(sent(403, FORBIDDEN));
        denials.before(sent(403, FORBIDDEN));

        assertAll(
                () -> assertThat(denials.isLogins(sent(401, UNAUTHORISED))).isTrue(),
                () -> assertThat(denials.isLogins(sent(403, FORBIDDEN))).isTrue(),
                () -> assertThat(denials.isLogins(sent(403, RULE))).isFalse());
    }

    private static TrySent sent(final int status, final String text) {
        return TrySent.builder().status(status).text(text).build();
    }
}
