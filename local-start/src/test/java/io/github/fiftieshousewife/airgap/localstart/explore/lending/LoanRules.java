package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import java.util.Map;
import java.util.Optional;

// The loan's rules the API document leaves out, as a real lending API has them: a field it lists that the application
// doesn't take, and a field it takes only without another, its error naming the one field
final class LoanRules {

    private LoanRules() {
    }

    static Optional<Response> broken(final Map<?, ?> body) {
        if (body.containsKey("buyDownFeeType")) {
            return Optional.of(Response.unsupported("buyDownFeeType", ""));
        }
        if (body.containsKey("fixedLength") && body.containsKey("fixedPrincipalPercentage")) {
            return Optional.of(Response.unsupported("fixedLength", " with a fixed share of the principal"));
        }
        return Optional.empty();
    }
}
