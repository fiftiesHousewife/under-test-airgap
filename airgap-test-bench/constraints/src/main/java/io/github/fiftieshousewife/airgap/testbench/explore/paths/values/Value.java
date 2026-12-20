package io.github.fiftieshousewife.airgap.testbench.explore.paths.values;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;

/**
 * What an expression evaluates to for one body: a value, which may be null as a field left out is, or undecided, when
 * the core can't tell from the body alone.
 */
@EqualsAndHashCode
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class Value {

    private static final Value NOT_DECIDED = new Value(false, null);
    private final boolean decided;
    private final Object value;

    /**
     * @param held a value, which may be null
     * @return it, decided
     */
    public static Value of(final Object held) {
        return new Value(true, held);
    }

    /** @return a value the core can't decide */
    public static Value undecided() {
        return NOT_DECIDED;
    }

    /** @return whether the value is decided */
    public boolean isDecided() {
        return decided;
    }

    /** @return the value, if it is decided and not null */
    public Optional<Object> held() {
        return decided ? Optional.ofNullable(value) : Optional.empty();
    }

    /** @return the value if it is decided and a JSON object, read as a map */
    public Optional<Map<?, ?>> asObject() {
        return held().filter(Map.class::isInstance).map(each -> (Map<?, ?>) each);
    }

    /** @return the value if it is decided and a JSON array, read as a list */
    public Optional<List<?>> asArray() {
        return held().filter(List.class::isInstance).map(each -> (List<?>) each);
    }

    /**
     * @param next what follows from the value
     * @return what follows, if the value is decided; else undecided
     */
    public Value then(final Function<Object, Value> next) {
        return decided ? next.apply(value) : this;
    }

    @Override
    public String toString() {
        return decided ? String.valueOf(value) : "undecided";
    }
}
