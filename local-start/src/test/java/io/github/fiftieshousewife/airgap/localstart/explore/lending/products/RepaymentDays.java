package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Errors;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LoanRules;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A product's repayment frequency, which must be sent and be one of those offered, a missing one failing both, and
// its two days of the month, which only a semi-monthly frequency takes and which are checked as a pair: either day
// sent needs the other, each within its range and the second after the first. Every error is reported at once, as a
// validator gathering them does
final class RepaymentDays {

    private static final String FREQUENCY_TYPE = "repaymentFrequencyType";
    private static final Errors PRODUCT = new Errors("loanproduct");
    private static final long SEMI_MONTHLY = 6;
    private static final List<Long> FREQUENCIES = Arrays.asList(0L, 1L, 2L, 3L, SEMI_MONTHLY);

    private RepaymentDays() {
    }

    // The product's errors: its allocation's, else those of its frequency and days
    static Optional<Response> wrong(final Map<?, ?> body) {
        final List<Map<String, Object>> errors = frequencyErrors(body);
        errors.addAll(days(body));
        return LoanRules.allocationMissing(body).map(Optional::of)
                .orElseGet(() -> errors.isEmpty() ? Optional.empty() : Optional.of(Response.invalid(errors)));
    }

    private static List<Map<String, Object>> frequencyErrors(final Map<?, ?> body) {
        final List<Map<String, Object>> errors = new ArrayList<>();
        final Optional<Long> frequency = BodyValues.wholeNumber(body, FREQUENCY_TYPE);
        if (!frequency.isPresent()) {
            errors.add(PRODUCT.mandatory(FREQUENCY_TYPE));
        }
        if (!frequency.map(FREQUENCIES::contains).orElse(false)) {
            errors.add(PRODUCT.of(FREQUENCY_TYPE, "is.not.one.of.expected.enumerations",
                    "The parameter `repaymentFrequencyType` must be one of [ 0, 1, 2, 3, 6 ] ."));
        }
        return errors;
    }

    private static List<Map<String, Object>> days(final Map<?, ?> body) {
        final List<Map<String, Object>> errors = new ArrayList<>();
        if (!Day.FIRST.isSent(body) && !Day.SECOND.isSent(body)) {
            return errors;
        }
        Day.FIRST.error(body).ifPresent(errors::add);
        Day.SECOND.error(body).ifPresent(errors::add);
        if (Day.SECOND.of(body).orElse(Long.MAX_VALUE) <= Day.FIRST.of(body).orElse(Long.MIN_VALUE)) {
            errors.add(PRODUCT.failed(Day.SECOND.field, "must.be.greater.than.first.repayment.day.of.month"));
        }
        notSemiMonthly(body).ifPresent(errors::add);
        return errors;
    }

    // The days are taken only for a semi-monthly frequency: the error names the first day if it was sent
    private static Optional<Map<String, Object>> notSemiMonthly(final Map<?, ?> body) {
        return BodyValues.wholeNumber(body, FREQUENCY_TYPE).orElse(0L) == SEMI_MONTHLY ? Optional.empty()
                : Optional.of(PRODUCT.failed((Day.FIRST.isSent(body) ? Day.FIRST : Day.SECOND).field,
                        "supported.only.for.semi.monthly.repayment.frequency"));
    }

    private enum Day {
        FIRST("firstRepaymentDayOfMonth", 1, 27),
        SECOND("secondRepaymentDayOfMonth", 2, 31);

        private final String field;
        private final int least;
        private final int most;

        Day(final String field, final int least, final int most) {
            this.field = field;
            this.least = least;
            this.most = most;
        }

        boolean isSent(final Map<?, ?> body) {
            return body.containsKey(field);
        }

        Optional<Long> of(final Map<?, ?> body) {
            return BodyValues.wholeNumber(body, field);
        }

        Optional<Map<String, Object>> error(final Map<?, ?> body) {
            final Optional<Long> day = of(body);
            if (!day.isPresent()) {
                return Optional.of(PRODUCT.mandatory(field));
            }
            return day.get() < least || day.get() > most ? Optional.of(PRODUCT.outOfRange(field, least, most))
                    : Optional.empty();
        }
    }
}
