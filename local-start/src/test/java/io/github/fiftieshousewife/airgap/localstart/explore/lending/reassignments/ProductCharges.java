package io.github.fiftieshousewife.airgap.localstart.explore.lending.reassignments;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// A loan product's charges, as an application assembles them: a method passed the product's currency returns the list,
// and throws a rule of the application's own when a charge holds another currency, which reads no field as a list
final class ProductCharges {

    private ProductCharges() {
    }

    static void create(final Map<?, ?> body) {
        final String currencyCode = String.valueOf(body.get("currencyCode"));
        final List<String> charges = chargesOf(body, currencyCode);
        charges.clear();
    }

    private static List<String> chargesOf(final Map<?, ?> body, final String currencyCode) {
        final List<String> charges = new ArrayList<>();
        if (body.containsKey("charges") && !"USD".equals(currencyCode)) {
            throw new CurrencyMismatch("Charge and Loan Product must have the same currency.");
        }
        return charges;
    }

    // The application's own exception for the rule
    static final class CurrencyMismatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        CurrencyMismatch(final String message) {
            super(message);
        }
    }
}
