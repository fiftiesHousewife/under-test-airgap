package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;

/**
 * An object the method makes, by its class's internal name and the index of the instruction that makes it, with what
 * its constructor stored in its fields where that is known.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class Made implements Expression {

    String type;
    int at;
    Map<String, Expression> fields;

    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    boolean readingParameters = fields.values().stream().anyMatch(Expression::readsParameters);

    /**
     * @param type the internal name of the object's class
     * @param at the index of the instruction that makes it
     */
    public Made(final String type, final int at) {
        this(type, at, Collections.emptyMap());
    }

    /**
     * @param type the internal name of the object's class
     * @param at the index of the instruction that makes it
     * @param fields what its constructor stored, by field
     */
    public Made(final String type, final int at, final Map<String, Expression> fields) {
        this.type = type;
        this.at = at;
        this.fields = Collections.unmodifiableMap(new TreeMap<>(fields));
    }

    @Override
    public int size() {
        return 1 + fields.values().stream().mapToInt(Expression::size).sum();
    }

    @Override
    public boolean readsParameters() {
        return isReadingParameters();
    }

    @Override
    public Expression substituted(final Substitution actual) {
        final Map<String, Expression> replaced = new TreeMap<>();
        fields.forEach((name, value) -> replaced.put(name, value.with(actual)));
        return new Made(type, at, replaced);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "new %s", Texts.simple(type));
    }
}
