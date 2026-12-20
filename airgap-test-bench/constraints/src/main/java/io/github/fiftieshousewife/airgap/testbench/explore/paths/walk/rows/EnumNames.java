package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

// The names of the enums whose static methods a condition calls, as written and in lower case, as values a field
// compared with one might take
public final class EnumNames {

    private static final int DEEPEST = 20;

    private EnumNames() {
    }

    public static List<Object> of(final ClassLoader app, final Condition c) {
        final List<Object> out = new ArrayList<>();
        for (final String owner : owners(c)) {
            for (final Object e : enumConstants(app, owner)) {
                out.add(((Enum<?>) e).name().toLowerCase(Locale.ROOT));
                out.add(((Enum<?>) e).name());
            }
        }
        return out;
    }

    private static Object[] enumConstants(final ClassLoader app, final String owner) {
        try {
            final Class<?> k = Class.forName(owner.replace('/', '.'), false, app);
            return k.isEnum() ? k.getEnumConstants() : new Object[0];
        } catch (Throwable notLoaded) {
            return new Object[0];
        }
    }

    public static Set<String> owners(final Condition c) {
        final Set<String> out = new TreeSet<>();
        collectOwners(c.getLeft(), out, 0);
        collectOwners(c.getRight(), out, 0);
        return out;
    }

    // The classes whose static methods a term calls
    private static void collectOwners(final Term e, final Set<String> out, final int d) {
        if (e == null || d > DEEPEST) {
            return;
        }
        if (e instanceof CallTo && ((CallTo) e).getReceiver() == null) {
            out.add(((CallTo) e).getOwner());
        }
        Terms.parts(e).forEach(x -> collectOwners(x, out, d + 1));
    }
}
