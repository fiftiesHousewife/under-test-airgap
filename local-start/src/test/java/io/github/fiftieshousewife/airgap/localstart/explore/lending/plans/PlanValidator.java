package io.github.fiftieshousewife.airgap.localstart.explore.lending.plans;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture.Checks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// A repayment plan's validator, as an application writes one with a validator builder: a frequency of 0, 1 or 2, a
// term of 1 to 36 months, a day of the month to start on from 1 to 28, which it requires, and a currency of three
// letters at most, none of which the document shows, and the day not even as a field. Every check
// runs, and one 400 that names no field is thrown from a helper, so the exception's first frame is the helper
final class PlanValidator {

    static final int MOST_MONTHS = 36;
    private static final int NAME_LENGTH = 40;
    private static final int CURRENCY_LETTERS = 3;
    private static final int LAST_DAY = 28;

    private PlanValidator() {
    }

    static void validateForCreate(final Map<?, ?> body) {
        final List<String> errors = new ArrayList<>();
        final Checks checks = new Checks(errors);
        checks.reset().parameter("name").value(body.get("name")).notNull().notExceedingLengthOf(NAME_LENGTH);
        checks.reset().parameter("frequency").value(whole(body, "frequency")).isOneOfTheseValues(0, 1, 2);
        checks.reset().parameter("termInMonths").value(whole(body, "termInMonths")).inMinMaxRange(1, MOST_MONTHS);
        checks.reset().parameter("startDay").value(whole(body, "startDay")).notNull().inMinMaxRange(1, LAST_DAY);
        checks.reset().parameter("currency").value(body.get("currency")).ignoreIfNull()
                .notExceedingLengthOf(CURRENCY_LETTERS);
        throwIfAny(errors);
    }

    // The field's whole number as the int the code parses it to: one too large for an int is the largest int
    static Integer whole(final Map<?, ?> body, final String field) {
        return BodyValues.wholeNumber(body, field).map(value -> (int) Math.min(value, Integer.MAX_VALUE))
                .orElse(null);
    }

    private static void throwIfAny(final List<String> errors) {
        if (!errors.isEmpty()) {
            throw new Response.Rejected(Response.invalid(Collections.singletonList(Collections.singletonMap(
                    "message", "Validation failed"))), null);
        }
    }
}
