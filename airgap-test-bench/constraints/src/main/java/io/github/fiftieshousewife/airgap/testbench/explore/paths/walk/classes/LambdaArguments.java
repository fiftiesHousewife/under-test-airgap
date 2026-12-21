package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// The slots a lambda's method sees: what it captured, then what it was called with
public final class LambdaArguments {

    private LambdaArguments() {
    }

    public static Map<Integer, Term> of(final LambdaOf lam, final List<Term> callArgs) {
        final List<Term> all = new ArrayList<>(lam.getCaptured());
        all.addAll(callArgs);
        final boolean hasReceiver = !lam.isStatic() && !all.isEmpty();
        return CallTo.bySlot(lam.getDescriptor(), hasReceiver ? all.get(0) : null,
                hasReceiver ? all.subList(1, all.size()) : all);
    }
}
