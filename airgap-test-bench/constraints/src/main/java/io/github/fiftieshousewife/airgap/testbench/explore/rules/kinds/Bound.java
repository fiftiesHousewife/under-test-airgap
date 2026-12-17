package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// A bound on a field: lower or upper, inclusive or exclusive, on a number, a text's length or a list's items. A value
// equal to the bound is within all but an exclusive bound. Of rules of equal rank the tightest stands for them all;
// any value meets every bound at once, as the tightest of each side does; of two, the tighter is the stricter, and the
// looser's bound the value only it takes, written as text of that length for a length. A list's items can't be
// counted from the value sent, so a bound on them judges nothing
final class Bound implements Kind {

    enum Measure { NUMBER, LENGTH, ITEMS }

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private final boolean fromBelow;
    private final boolean exclusive;
    private final Measure measure;

    private Bound(final boolean fromBelow, final boolean exclusive, final Measure measure) {
        this.fromBelow = fromBelow;
        this.exclusive = exclusive;
        this.measure = measure;
    }

    static Bound lower(final Measure measure, final boolean exclusive) {
        return new Bound(true, exclusive, measure);
    }

    static Bound upper(final Measure measure, final boolean exclusive) {
        return new Bound(false, exclusive, measure);
    }

    @Override
    public Optional<Boolean> judged(final Held rule, final Map<String, String> body) {
        final String value = body.get(rule.getPath());
        return value == null ? Optional.empty() : measured(value)
                .flatMap(measure -> bound(rule).map(bound -> isWithin(measure.compareTo(bound))));
    }

    @Override
    public boolean isLimit() {
        return true;
    }

    @Override
    public <T extends Held> Optional<Combination<T>> combined(final List<T> sameRank) {
        if (!sameRank.stream().allMatch(rule -> bound(rule).isPresent())) {
            return Optional.empty();
        }
        final Comparator<T> byBound = Comparator.comparing(rule -> bound(rule).orElse(BigDecimal.ZERO));
        return (fromBelow ? sameRank.stream().max(byBound) : sameRank.stream().min(byBound))
                .map(tightest -> new Combination<>(tightest, tightest.getValues()));
    }

    @Override
    public boolean canMeetAll(final List<? extends Held> stating) {
        return stating.stream().allMatch(rule -> bound(rule).isPresent());
    }

    @Override
    public <T extends Held> Optional<Order<T>> ordered(final T one, final T other) {
        return bound(one).flatMap(first -> bound(other).map(second -> order(one, other, first.compareTo(second))));
    }

    // The two ordered by their bounds compared: a lower bound the higher, an upper the lower, is the stricter
    private <T extends Held> Order<T> order(final T one, final T other, final int compared) {
        final boolean oneStricter = fromBelow ? compared > 0 : compared < 0;
        final T looser = oneStricter ? other : one;
        final String value = looser.getValues().get(0);
        return new Order<>(oneStricter ? one : other, looser, measure == Measure.LENGTH ? ofLength(value) : value);
    }

    private Optional<BigDecimal> measured(final String value) {
        if (measure == Measure.ITEMS) {
            return Optional.empty();
        }
        return measure == Measure.LENGTH ? Optional.of(new BigDecimal(value.length())) : numberOf(value);
    }

    private boolean isWithin(final int compared) {
        final int beyond = fromBelow ? -compared : compared;
        return exclusive ? beyond < 0 : beyond <= 0;
    }

    private static Optional<BigDecimal> bound(final Held rule) {
        return rule.getValues().size() == 1 ? numberOf(rule.getValues().get(0)) : Optional.empty();
    }

    private static Optional<BigDecimal> numberOf(final String text) {
        return text != null && NUMBER.matcher(text).matches() ? Optional.of(new BigDecimal(text)) : Optional.empty();
    }

    private static String ofLength(final String bound) {
        return String.join("", Collections.nCopies(new BigDecimal(bound).intValue(), "x"));
    }
}
