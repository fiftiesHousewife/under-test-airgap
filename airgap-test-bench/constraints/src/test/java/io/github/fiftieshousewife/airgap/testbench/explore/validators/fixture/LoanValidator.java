package io.github.fiftieshousewife.airgap.testbench.explore.validators.fixture;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// A validator that checks each field of a loan's body through the builder, one chain a field, and throws once with
// every error. A field of a list's items is named by its list and its own name; the collateral's fields are checked in
// a class of their own the builder is passed to. Its own throw is in a helper, so a failure's frame is the helper, one
// frame below the chains
public final class LoanValidator {

    public static final int MOST_MONTHS = 36;
    private static final int NAME_LENGTH = 100;

    public void validateForCreate(final Map<String, Object> json) {
        final List<String> errors = new ArrayList<>();
        final Checks checks = new Checks(errors);
        checks.reset().parameter("name").value(json.get("name")).notNull().notExceedingLengthOf(NAME_LENGTH);
        checks.reset().parameter("termInMonths").value(json.get("termInMonths")).inMinMaxRange(1, MOST_MONTHS);
        checks.reset().parameter("frequency").value(json.get("frequency")).isOneOfTheseValues(0, 1, 2);
        checks.reset().parameter("indexed").value(json.get("indexed")).isOneOfTheseValues(true, false);
        checks.reset().parameter("currency").value(json.get("currency")).ignoreIfNull().notExceedingLengthOf(3);
        checks.reset().parameter("graceDays").value(json.get("graceDays")).integerGreaterThanZero();
        checks.reset().parameter("charges").parameterAtIndexArray("amount", 1).value(json.get("amount"))
                .zeroOrPositiveAmount();
        CollateralData.validateAndParse(checks, json);
        throwIfAny(errors);
    }

    private static void throwIfAny(final List<String> errors) {
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join(", ", errors));
        }
    }
}
