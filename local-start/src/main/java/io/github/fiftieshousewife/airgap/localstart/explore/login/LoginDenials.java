package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

// The shapes of the denials before the token (see LoginTexts#shapeOf): a denial is the login's if it has the shape most
// of them had, as an application's own 403 for a rule a request breaks has another; any is, if none came before it
final class LoginDenials {

    private final Map<String, Integer> beforeToken = new HashMap<>();

    static boolean isDenial(final int status) {
        return status == 401 || status == 403;
    }

    void before(final TrySent response) {
        if (isDenial(response.getStatus())) {
            beforeToken.merge(LoginTexts.shapeOf(response.getText()), 1, Integer::sum);
        }
    }

    boolean isLogins(final TrySent response) {
        return isDenial(response.getStatus()) && (beforeToken.isEmpty() || beforeToken.entrySet().stream()
                .max(Comparator.comparing(Map.Entry::getValue)).map(Map.Entry::getKey)
                .filter(LoginTexts.shapeOf(response.getText())::equals).isPresent());
    }
}
