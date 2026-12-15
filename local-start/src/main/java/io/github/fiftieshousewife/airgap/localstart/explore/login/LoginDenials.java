package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

// The shapes of the denials before the token (see LoginTexts#shapeOf): a 401 is the login's whatever its shape, as HTTP
// says no valid login was sent; a 403 if it has the shape most denials had, as an application's own 403 for a rule a
// request breaks has another; any is, if none came before it
final class LoginDenials {

    private static final int UNAUTHORISED = 401;

    private final Map<String, Integer> beforeToken = new HashMap<>();

    static boolean isDenial(final int status) {
        return status == UNAUTHORISED || status == 403;
    }

    void before(final TrySent response) {
        if (isDenial(response.getStatus())) {
            beforeToken.merge(LoginTexts.shapeOf(response.getText()), 1, Integer::sum);
        }
    }

    boolean isLogins(final TrySent response) {
        return response.getStatus() == UNAUTHORISED || isDenial(response.getStatus()) && hasTheUsualShape(response);
    }

    private boolean hasTheUsualShape(final TrySent response) {
        return beforeToken.isEmpty() || beforeToken.entrySet().stream().max(Comparator.comparing(Map.Entry::getValue))
                .map(Map.Entry::getKey).filter(LoginTexts.shapeOf(response.getText())::equals).isPresent();
    }
}
