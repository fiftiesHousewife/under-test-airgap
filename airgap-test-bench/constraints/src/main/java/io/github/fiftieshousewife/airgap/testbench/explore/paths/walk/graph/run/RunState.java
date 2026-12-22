package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Edge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.InCaller;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

// Where a run is: the calls to return to, innermost first; the frames a condition is put into the handler's terms
// through, each the method whose terms the next method's parameters are in; the method and node it is at; and the
// gates it has passed, the last first; and the loops over a list's items it is in and has left. A run comes to a
// gate it passed again in the same pass only round another loop, and is then a place of its own, so such a loop is
// run once and left. The calls and the frames differ only inside a lambda passed in, whose frame is on the frames of
// the method that made it. Each is shared with the runs it branched from
@Builder(toBuilder = true)
final class RunState {

    @Getter(AccessLevel.PACKAGE)
    private final Link<Return> calls;
    @Getter(AccessLevel.PACKAGE)
    private final Link<Frame> frames;
    @Getter(AccessLevel.PACKAGE)
    private final MethodRef method;
    @Getter(AccessLevel.PACKAGE)
    private final Node node;
    private final Link<Passed> passed;
    @Getter(AccessLevel.PACKAGE)
    @Builder.Default
    private final Rounds rounds = Rounds.NONE;

    static List<RunState> starts(final HandlerGraph graph) {
        return RunState.builder().build().entries(graph, graph.handler());
    }

    int depth() {
        return Link.size(calls);
    }

    // The calls on the way, the method, the node and the loops' passes: all the run from here depends on
    List<Object> key() {
        return Arrays.asList(place(), rounds.key());
    }

    private String place() {
        final StringBuilder out = new StringBuilder();
        for (Link<Return> c = calls; c != null; c = c.rest) {
            out.append(c.head.getCaller()).append('@').append(c.head.getCall().getAt()).append('>');
        }
        final String again = takenHere().isEmpty() ? "" : "#again";
        return out.append(method).append('@').append(node.getAt()).append(again).toString();
    }

    // The edges this run took before at the gate it is at, in the same call: none but on a way round a loop
    Set<Edge> takenHere() {
        final Set<Edge> out = new HashSet<>();
        for (Link<Passed> p = passed; p != null; p = p.rest) {
            if (p.head.getGate() == node && p.head.getCall() == calls && p.head.getRound() == rounds) {
                out.add(p.head.getTaken());
            }
        }
        return out;
    }

    Route route(final boolean nowhereNext) {
        final List<Passed> gates = Link.toList(passed);
        Collections.reverse(gates);
        return Route.builder()
                .gates(gates)
                .method(method)
                .end(node)
                .depth(depth())
                .thrownOut(nowhereNext && node.getKind() == NodeKind.THROW)
                .build();
    }

    Term inHandler(final Term own, final InCaller inCaller) {
        Term t = own;
        for (Link<Frame> f = frames; f != null && t != null; f = f.rest) {
            t = inCaller.termInCaller(f.head.getCaller(), f.head.getActuals(), t);
        }
        return t;
    }

    RunState withRounds(final Rounds in) {
        return toBuilder().rounds(in).build();
    }

    Condition inHandler(final Condition own, final InCaller inCaller) {
        Condition c = own;
        for (Link<Frame> f = frames; f != null && c != null; f = f.rest) {
            c = inCaller.inCaller(f.head.getCaller(), f.head.getActuals(), c);
        }
        return c;
    }

    List<RunState> through(final HandlerGraph graph, final Passed gate) {
        return toBuilder().passed(new Link<>(gate, passed)).build().at(graph, gate.getTaken().getTo());
    }

    List<RunState> after(final HandlerGraph graph, final Node from) {
        return from.getEdges()
                .stream()
                .flatMap(e -> at(graph, e.getTo()).stream())
                .collect(Collectors.toList());
    }

    List<RunState> into(final HandlerGraph graph, final MethodRef target) {
        return called(new Link<>(new Frame(method, node.getActuals()), frames)).entries(graph, target);
    }

    RunState outOfCall() {
        final Return r = calls.head;
        return toBuilder().calls(calls.rest).frames(r.getFrames()).method(r.getCaller()).node(r.getCall()).build();
    }

    RunState called(final Link<Frame> inner) {
        return toBuilder().calls(new Link<>(new Return(method, node, frames), calls)).frames(inner).build();
    }

    List<RunState> entries(final HandlerGraph graph, final MethodRef m) {
        final RunState in = toBuilder().method(m).build();
        return graph.graph(m)
                .getEntry()
                .stream()
                .flatMap(at -> in.at(graph, at).stream())
                .collect(Collectors.toList());
    }

    List<RunState> at(final HandlerGraph graph, final int instruction) {
        final Optional<Node> n = graph.graph(method).at(instruction);
        return n.map(x -> Collections.singletonList(toBuilder().node(x)
                        .rounds(rounds.leaving(r -> Rounding.stays(this, r, x)))
                        .build()))
                .orElse(Collections.emptyList());
    }
}
