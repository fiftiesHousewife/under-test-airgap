package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.function.UnaryOperator;
import lombok.Getter;

/**
 * The value a loop takes each time round: each key of a map or of the body, or each item of a list the loop iterates.
 * A judge gives it the key or the item it holds at that moment, and none where it holds none, so a condition on it is
 * judged for one key or item at a time, never for the first alone. An item names the place its loop takes it at, so
 * two loops over one list, one in the other or one after the other, each hold an item of their own.
 */
@Getter
public final class Each extends Term {

    private static final long serialVersionUID = 3L;
    private final Term of;
    private final String takenAt;

    private Each(final Term of, final String takenAt) {
        this.of = of;
        this.takenAt = takenAt;
    }

    /** @return each key of a map, or of the body where the map is the body's */
    public static Each key(final Term of) {
        return new Each(of, null);
    }

    /** @return each item of a list the loop taking items at the place given iterates */
    public static Each item(final Term of, final String takenAt) {
        return new Each(of, takenAt);
    }

    /**
     * @return the item a loop takes from the list, as the walk makes it for a list of each kind: the body's own item
     *     where the list is the body's, the element added where the walk built the list, else each item of it
     */
    public static Term itemOf(final Term list, final String takenAt) {
        if (list instanceof Collected) {
            return ((Collected) list).element();
        }
        if (list instanceof FirstItem) {
            return list;
        }
        return list instanceof BodyRead ? new FirstItem(list) : item(list, takenAt);
    }

    /**
     * @return the ways, each on a loop's item undecided: an earlier item may have left the loop before the place they
     *     reach, so it is reached for an item only where each item before it stayed in the loop
     */
    public static List<List<Condition>> mayHaveLeft(final List<List<Condition>> ways) {
        return ways.stream()
                .map(way -> way.stream().anyMatch(Each::readsAnItem) ? withEarlierItems(way) : way)
                .collect(Collectors.toList());
    }

    private static boolean readsAnItem(final Condition c) {
        return Stream.of(c.getLeft(), c.getRight())
                .flatMap(Terms::within)
                .anyMatch(Each::isItem);
    }

    private static List<Condition> withEarlierItems(final List<Condition> way) {
        final List<Condition> more = new ArrayList<>(way);
        more.add(new Condition("!=", new Unknown("an earlier item may have left the loop"), new Const(0)));
        return more;
    }

    /** @return the item the same loop takes from another list, as a caller's list put in for a parameter */
    public Term over(final Term list) {
        return itemOf(list, takenAt);
    }

    /** @return whether it is each key of a map */
    public static boolean isKey(final Term t) {
        return t instanceof Each && ((Each) t).takenAt == null;
    }

    /** @return whether it is each item of a list */
    public static boolean isItem(final Term t) {
        return t instanceof Each && ((Each) t).takenAt != null;
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final Term o = part(f, of);
        return o == of ? this : new Each(o, takenAt);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof Each && Objects.equals(((Each) o).takenAt, takenAt) && Objects.equals(((Each) o).of, of);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(of, takenAt);
    }

    @Override
    public String toString() {
        if (takenAt != null) {
            return "eachItem(" + of + ")";
        }
        return of == null || !BodyPaths.mentionsBody(of) ? "eachKey(body)" : "eachKey(" + of + ")";
    }
}
