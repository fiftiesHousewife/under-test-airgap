package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Type;

// The slots a lambda's method sees: what it captured, then what it was called with
public final class LambdaArguments {

    private LambdaArguments() {
    }

    public static Map<Integer, Term> of(final LambdaOf lam, final List<Term> callArgs) {
        final List<Term> all = new ArrayList<>(lam.getCaptured());
        all.addAll(callArgs);
        final Map<Integer, Term> actual = new HashMap<>();
        int slot = 0;
        int k = 0;
        if (!lam.isStatic() && !all.isEmpty()) {
            actual.put(slot++, all.get(k++));
        }
        for (final Type t : Type.getArgumentTypes(lam.getDescriptor())) {
            if (k < all.size()) {
                actual.put(slot, all.get(k++));
            }
            slot += t.getSize();
        }
        return actual;
    }
}
