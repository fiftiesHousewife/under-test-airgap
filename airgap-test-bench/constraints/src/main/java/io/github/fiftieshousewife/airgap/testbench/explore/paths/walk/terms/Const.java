package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.Getter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;

/**
 * A constant the code loads. Its value is null or of a type whose hash is worked out from its content, so a constant
 * read back from a paths file in another JVM equals, and hashes as, the one built there.
 */
@Getter
@SuppressWarnings("serial")
public final class Const extends Term {

    private static final long serialVersionUID = 1L;
    private static final Set<Class<?>> HASHED_BY_CONTENT = new HashSet<>(Arrays.asList(String.class, Integer.class,
            Long.class, Float.class, Double.class, Short.class, Byte.class, Character.class, Boolean.class, Type.class,
            Handle.class, ClassLiteral.class));
    private final Object value;

    public Const(final Object value) {
        if (value != null && !HASHED_BY_CONTENT.contains(value.getClass())) {
            throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "A constant of %s may hash differently in another JVM", value.getClass().getName()));
        }
        this.value = value;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Const && Objects.equals(((Const) o).value, value);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(value);
    }

    @Override
    public String toString() {
        return value instanceof String ? '"' + (String) value + '"' : String.valueOf(value);
    }
}
