package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// A working-capital product's payment allocations, each checked on its own before the product's other fields, the
// first failure thrown alone with the field "id" and a code of its own: a transaction type of those offered, exactly
// six rules, each with its order, between 1 and 6, and each rule one the code turns into an AllocationRule
final class WorkingCapitalAllocations {

    private static final List<String> TYPES = Arrays.asList("DEFAULT", "REPAYMENT", "PAYOUT_REFUND",
            "GOODWILL_CREDIT", "CHARGE_ADJUSTMENT");
    private static final int RULE_COUNT = 6;

    private WorkingCapitalAllocations() {
    }

    static void check(final Map<?, ?> body) {
        final Object allocations = body.get("paymentAllocation");
        for (final Object each : allocations instanceof List ? (List<?>) allocations : Collections.emptyList()) {
            if (each instanceof Map) {
                checkOne((Map<?, ?>) each);
            }
        }
    }

    private static void checkOne(final Map<?, ?> allocation) {
        final Object type = allocation.get("transactionType");
        if (!TYPES.contains(String.valueOf(type))) {
            throw rejected("wc-payment-allocation.with.not.valid.transaction.type", String.format(Locale.ROOT,
                    "Invalid paymentAllocation.transactionType '%s'. Supported values: %s", type, TYPES), null);
        }
        final List<?> rules = rules(allocation.get("paymentAllocationOrder"));
        if (rules.size() != RULE_COUNT) {
            throw rejected("wc-payment-allocation-order.must.contain.6.entries", String.format(Locale.ROOT,
                    "Each provided payment allocation must contain exactly 6 allocation rules, but %d were provided",
                    rules.size()), null);
        }
        rules.forEach(rule -> checkRule((Map<?, ?>) rule));
    }

    private static List<?> rules(final Object orders) {
        return orders instanceof List ? (List<?>) orders : Collections.emptyList();
    }

    private static void checkRule(final Map<?, ?> rule) {
        if (!rule.containsKey("order")) {
            throw rejected("wc-payment-allocation-order.order.required",
                    "Each paymentAllocationOrder entry must have an 'order' field.", null);
        }
        if (!BodyValues.wholeNumber(rule, "order").filter(value -> value >= 1 && value <= RULE_COUNT).isPresent()) {
            throw rejected("wc-payment-allocation.invalid.order", "The provided orders must be between 1 and 6", null);
        }
        checkName(rule);
    }

    private static void checkName(final Map<?, ?> rule) {
        try {
            AllocationRule.valueOf(String.valueOf(rule.get("paymentAllocationRule")));
        } catch (IllegalArgumentException unknown) {
            throw rejected("wc-payment-allocation.invalid.allocation.type",
                    "One or more payment allocation types are invalid or not recognized", unknown);
        }
    }

    private static Response.Rejected rejected(final String code, final String message, final Throwable cause) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", message);
        error.put("defaultUserMessage", message);
        error.put("userMessageGlobalisationCode", code);
        error.put("parameterName", "id");
        return new Response.Rejected(Response.invalid(Collections.singletonList(error)), cause);
    }
}
