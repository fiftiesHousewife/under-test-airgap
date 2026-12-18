package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// A closed set a field's value belongs to. Rules of equal firmness are intersected, keeping the first rule's order;
// sets that share no value stay the first, a conflict. One value meets every stating source's set where they share one.
// Of two, a set inside the other is the stricter, else the firmer source's, and the looser's first value outside it is
// the value only the looser takes. A set seen in parts, as values the code was seen to take, may be one set with
// another it shares a value with
final class ClosedSet implements Kind {

    @Override
    public Verdict verdict(final Held rule, final RequestValues values) {
        return Verdict.of(Sent.valueToCheck(rule, values).map(rule.getValues()::contains));
    }

    @Override
    public <T extends Held> Optional<Combination<T>> combination(final List<T> sameRank) {
        final List<String> common = new ArrayList<>(sameRank.get(0).getValues());
        sameRank.forEach(rule -> common.retainAll(rule.getValues()));
        return common.isEmpty() ? Optional.empty() : Optional.of(new Combination<>(sameRank.get(0), common));
    }

    @Override
    public boolean canMeetAll(final List<? extends Held> stating) {
        return stating.get(0).getValues().stream()
                .anyMatch(value -> stating.stream().allMatch(rule -> rule.getValues().contains(value)));
    }

    @Override
    public boolean isSeenInParts() {
        return true;
    }

    @Override
    public <T extends Held> Optional<Order<T>> order(final T one, final T other) {
        final boolean oneInside = other.getValues().containsAll(one.getValues());
        final boolean otherInside = one.getValues().containsAll(other.getValues());
        final boolean oneStricter = oneInside || !otherInside && one.firmness() <= other.firmness();
        final T stricter = oneStricter ? one : other;
        final T looser = oneStricter ? other : one;
        return Optional.of(new Order<>(stricter, looser, looser.getValues().stream()
                .filter(value -> !stricter.getValues().contains(value))
                .findFirst()
                .orElse(null)));
    }
}
