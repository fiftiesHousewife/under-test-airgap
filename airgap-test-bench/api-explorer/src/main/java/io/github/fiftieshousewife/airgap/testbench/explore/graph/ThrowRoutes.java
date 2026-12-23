package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

// The route a run takes to the throw a request met: one ending in a throw of its exception at the innermost of its
// frames that a route reaches, of the first few found. The throw may be at any of the innermost few frames, as the
// first is where the exception was made, a factory may make it for a lambda that an optional's orElseThrow calls, the
// optional throwing it in the frame that called it, and a call that may fail ends a route at the caller's frame too
final class ThrowRoutes {

    private static final int MOST_FRAMES = 4;
    private static final int MOST_ROUTES = 8;

    private ThrowRoutes() {
    }

    static Optional<Route> of(final GraphRun.GraphRunBuilder run, final Fault fault) {
        final List<String> frames = thrownFrom(fault.getFrames());
        final ToIntFunction<Route> frame = r -> IntStream.range(0, frames.size())
                .filter(i -> isThrowAt(r, frames.get(i)))
                .findFirst()
                .orElse(frames.size());
        return run.toward(fault.getException().replace('.', '/'))
                .build()
                .all(r -> frame.applyAsInt(r) < frames.size(), MOST_ROUTES)
                .stream()
                .min(Comparator.comparingInt(frame));
    }

    // The frames a throw may have been thrown from, the innermost first
    static List<String> thrownFrom(final List<String> frames) {
        return frames == null ? Collections.emptyList() : frames.subList(0, Math.min(MOST_FRAMES, frames.size()));
    }

    // A route ending in a throw at the frame given, a.b.C.method:12
    static boolean isThrowAt(final Route r, final String at) {
        return r.getEnd().getKind() == NodeKind.THROW && at.equals(String.format(Locale.ROOT, "%s.%s:%d",
                r.getMethod().getOwner().replace('/', '.'), r.getMethod().getName(), r.getEnd().getLine()));
    }
}
