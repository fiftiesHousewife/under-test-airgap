package io.github.fiftieshousewife.airgap.localstart.explore.lending.shared;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// The rules the API document leaves out, as a real lending API has them: a loan's field it lists that the application
// doesn't take, and one it takes only without another, its error naming the one field; a loan in a group the client
// isn't in, rejected as a broken rule; and a product's allocation, an array the document marks optional, that must hold
// an item with a transaction type and an order with a rule
public final class LoanRules {

    private LoanRules() {
    }

    public static Optional<Response> broken(final Map<?, ?> body) {
        if (body.containsKey("buyDownFeeType")) {
            return Optional.of(Response.unsupported("buyDownFeeType", ""));
        }
        if (body.containsKey("groupId")) {
            return Optional.of(Response.ruleBroken(String.format(Locale.ROOT,
                    "Client with identifier %s is not in Group with identifier %s", body.get("clientId"),
                    body.get("groupId"))));
        }
        if (body.containsKey("fixedLength") && body.containsKey("fixedPrincipalPercentage")) {
            return Optional.of(Response.unsupported("fixedLength", " with a fixed share of the principal"));
        }
        return Optional.empty();
    }

    public static Optional<Response> allocationMissing(final Map<?, ?> body) {
        final Object allocation = body.get("allocation");
        final boolean held = allocation instanceof List && ((List<?>) allocation).stream()
                .anyMatch(item -> item instanceof Map && ((Map<?, ?>) item).get("transactionType") != null
                        && holdsARule(((Map<?, ?>) item).get("orders")));
        return held ? Optional.empty() : Optional.of(Response.mandatory("allocation"));
    }

    private static boolean holdsARule(final Object orders) {
        return orders instanceof List && ((List<?>) orders).stream()
                .anyMatch(order -> order instanceof Map && ((Map<?, ?>) order).get("rule") != null);
    }
}
