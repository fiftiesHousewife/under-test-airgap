package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

// Where a run is: the calls to return to, innermost first; the frames a condition is put into the handler's terms
// through, each the method whose terms the next method's parameters are in; the method and node it is at; and the
// gates it has passed, the last first. A run comes to a gate it passed again only round a loop, and is then a place
// of its own, so each loop is run once and left. The calls and the frames differ only inside a lambda passed in,
// whose frame is on the frames of the method that made it. Each is shared with the runs it branched from
@Builder(toBuilder = true)
final class RunState {

    private final Link<Return> calls;
    private final Link<Frame> frames;
    @Getter(AccessLevel.PACKAGE)
    private final MethodRef method;
    @Getter(AccessLevel.PACKAGE)
    private final Node node;
    private final Link<Passed> passed;

    static List<RunState> starts(final HandlerGraph graph) {
        return RunState.builder().build().entries(graph, graph.handler());
    }

    int depth() {
        return Link.size(calls);
    }

    // Where the run is: the calls on the way, the method and the node; the run from here on depends only on these
    String key() {
        final StringBuilder out = new StringBuilder();
        for (Link<Return> c = calls; c != null; c = c.rest) {
            out.append(c.head.getCaller()).append('@').append(c.head.getCall().getAt()).append('>');
        }
        return out.append(method)
                .append('@')
                .append(node.getAt())
                .append(takenHere().isEmpty() ? "" : "#again")
                .toString();
    }

    // The edges this run took before at the gate it is at, in the same method: none but on a way round a loop
    Set<Edge> takenHere() {
        final Set<Edge> out = new HashSet<>();
        for (Link<Passed> p = passed; p != null; p = p.rest) {
            if (p.head.getGate() == node && p.head.getMethod().equals(method)) {
                out.add(p.head.getTaken());
            }
        }
        return out;
    }

    Route route() {
        final List<Passed> gates = Link.toList(passed);
        Collections.reverse(gates);
        return new Route(gates, method, node, depth());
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

    // Into the lambda the call's receiver holds: one made here, or a parameter followed up the frames to the method
    // that passed the lambda in, the call's arguments put into that method's terms on the way
    List<RunState> intoLambda(final HandlerGraph graph, final InCaller inCaller) {
        final LambdaLookup found = new LambdaLookup(node, method, frames);
        while (found.receiver instanceof Param && found.below != null) {
            found.up(inCaller);
        }
        if (!(found.receiver instanceof LambdaOf)) {
            return Collections.emptyList();
        }
        final LambdaOf l = (LambdaOf) found.receiver;
        final Frame frame = new Frame(found.maker, LambdaRuns.actuals(l, found.args));
        return called(new Link<>(frame, found.below)).entries(graph, LambdaRuns.method(l));
    }

    // Back in the caller, on from its call; none once the handler returns
    List<RunState> returned(final HandlerGraph graph) {
        return calls == null ? Collections.emptyList() : outOfCall().after(graph, calls.head.getCall());
    }

    // On from the catch block that catches what the node throws: one around the throw, then around each call on the
    // way back out; none where the handler throws it
    List<RunState> caught(final HandlerGraph graph, final BiPredicate<String, String> catches) {
        final String type = node.thrownType();
        for (RunState at = this; at != null; at = at.calls == null ? null : at.outOfCall()) {
            final Optional<Catch> c = Catch.taking(at.node, type, catches);
            if (c.isPresent()) {
                return at.at(graph, c.get().getTo());
            }
        }
        return Collections.emptyList();
    }

    private RunState outOfCall() {
        final Return r = calls.head;
        return toBuilder().calls(calls.rest).frames(r.getFrames()).method(r.getCaller()).node(r.getCall()).build();
    }

    private RunState called(final Link<Frame> inner) {
        return toBuilder().calls(new Link<>(new Return(method, node, frames), calls)).frames(inner).build();
    }

    private List<RunState> entries(final HandlerGraph graph, final MethodRef m) {
        final RunState in = toBuilder().method(m).build();
        return graph.graph(m)
                .getEntry()
                .stream()
                .flatMap(at -> in.at(graph, at).stream())
                .collect(Collectors.toList());
    }

    private List<RunState> at(final HandlerGraph graph, final int instruction) {
        final Optional<Node> n = graph.graph(method).at(instruction);
        return n.map(x -> Collections.singletonList(toBuilder().node(x).build())).orElse(Collections.emptyList());
    }
}
