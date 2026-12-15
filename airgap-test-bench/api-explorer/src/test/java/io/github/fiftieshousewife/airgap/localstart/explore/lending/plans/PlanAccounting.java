package io.github.fiftieshousewife.airgap.localstart.explore.lending.plans;

import java.util.Map;

// A plan's accounting, checked after its validator: accrual accounting needs an expense account, which the 403 that
// says so doesn't name as a field
final class PlanAccounting {

    private PlanAccounting() {
    }

    static boolean isComplete(final Map<?, ?> body) {
        return !Integer.valueOf(PlanValidator.ACCRUAL).equals(PlanValidator.whole(body, "accountingRule"))
                || body.get("expenseAccountId") != null;
    }
}
