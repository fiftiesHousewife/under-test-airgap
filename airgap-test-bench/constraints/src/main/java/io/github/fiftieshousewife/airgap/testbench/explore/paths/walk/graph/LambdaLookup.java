package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;
import java.util.stream.Collectors;

// The lambda an interface's call runs, looked for up a run's frames: what holds it so far, the method whose terms that
// is in, the frames below that method, and the call's arguments in that method's terms
final class LambdaLookup {

    Term receiver;
    MethodRef maker;
    Link<Frame> below;
    List<Term> args;

    LambdaLookup(final Node call, final MethodRef in, final Link<Frame> frames) {
        this.receiver = call.getActuals().get(0);
        this.maker = in;
        this.below = frames;
        this.args = LambdaRuns.arguments(call.getActuals(), false);
    }

    // One frame up: the parameter's argument there, and the call's arguments in that method's terms
    void up(final InCaller inCaller) {
        final Frame f = below.head;
        receiver = f.getActuals().get(((Param) receiver).getSlot());
        args = args.stream()
                .map(a -> inCaller.termInCaller(f.getCaller(), f.getActuals(), a))
                .collect(Collectors.toList());
        maker = f.getCaller();
        below = below.rest;
    }
}
