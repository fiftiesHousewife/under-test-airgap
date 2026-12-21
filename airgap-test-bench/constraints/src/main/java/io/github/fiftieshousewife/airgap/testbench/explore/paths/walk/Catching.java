package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms.simple;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.CatchBlocks;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.RefusedSaves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Receivers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

// The catch blocks around an instruction: a site in a handler is reached when a call in the guarded code that reads
// the request throws, and an exception made inside a try that catches it is no site
final class Catching {

    private final MethodWalk w;
    private final Declared declared;
    private final CatchBlocks blocks;
    private final RefusedSaves refused;

    Catching(final MethodWalk w) {
        this.w = w;
        this.declared = new Declared(w.g.classes, w.g.throwables);
        this.blocks = new CatchBlocks(w.g.classes, w.g.throwables);
        this.refused = new RefusedSaves(w.g.mappers, w.g.throwables);
    }

    List<List<Condition>> caught(final int i) {
        List<List<Condition>> out = Collections.singletonList(Collections.emptyList());
        for (final List<TryCatchBlockNode> blocks : handlersAround(i).values()) {
            final Set<Condition> ways = ways(blocks);
            if (!ways.isEmpty()) {
                out = product(out, ways);
            }
        }
        return out;
    }

    boolean caughtHere(final int i, final String type) {
        return blocks.caught(w.m, i, type);
    }

    // A saved row the database refuses, caught around the save or the call it is reached through, ends the request
    // with what the innermost catch block throws in its place
    Site rethrown(final int i, final Site saved) {
        if (saved.getRethrownAs() != null) {
            return saved;
        }
        final String type = refused.thrownInPlace(w.flow, i, this::calledThrows);
        return type == null ? saved : saved.toBuilder().rethrownAs(type).build();
    }

    private List<RefusedSaves.Thrown> calledThrows(final MethodInsnNode mi) {
        if (!w.g.classes.names().contains(mi.owner)) {
            return Collections.emptyList();
        }
        return w.g.dispatch.targets(mi.owner, mi.name, mi.desc)
                .stream()
                .flatMap(t -> w.called(t).getPaths().stream())
                .filter(p -> p.getSite().getThrown() != null)
                .map(p -> new RefusedSaves.Thrown(p.getSite().getThrown(), p.getConditions()))
                .collect(Collectors.toList());
    }

    private Map<Integer, List<TryCatchBlockNode>> handlersAround(final int i) {
        final Map<Integer, List<TryCatchBlockNode>> byHandler = new TreeMap<>();
        for (final TryCatchBlockNode t : w.m.tryCatchBlocks) {
            final int handler = w.m.instructions.indexOf(t.handler);
            if (i >= handler && inHandler(handler, i)) {
                byHandler.computeIfAbsent(handler, ignoredK -> new ArrayList<>()).add(t);
            }
        }
        return byHandler;
    }

    private boolean inHandler(final int handler, final int i) {
        return IntStream.range(handler, i)
                .map(j -> w.m.instructions.get(j).getOpcode())
                .noneMatch(op -> OpcodeNames.ends(op) || op == Opcodes.GOTO);
    }

    private Set<Condition> ways(final List<TryCatchBlockNode> blocks) {
        final String thrown = "throws " + blocks.stream()
                .map(x -> x.type == null ? "anything" : simple(x.type))
                .collect(Collectors.joining("|"));
        final List<String> caught = blocks.stream().map(x -> x.type).collect(Collectors.toList());
        final Set<Condition> ways = new LinkedHashSet<>();
        for (final TryCatchBlockNode t : blocks) {
            IntStream.range(w.m.instructions.indexOf(t.start), w.m.instructions.indexOf(t.end))
                    .filter(j -> mayThrow(j, caught))
                    .mapToObj(this::guarded)
                    .filter(Objects::nonNull)
                    .forEach(called -> ways.add(new Condition(thrown, called, null)));
        }
        return ways;
    }

    private boolean mayThrow(final int j, final List<String> caught) {
        final AbstractInsnNode in = w.m.instructions.get(j);
        return !(in instanceof MethodInsnNode) || declared.mayThrow((MethodInsnNode) in, caught);
    }

    private Term guarded(final int j) {
        if (!isCallWithArguments(j)) {
            return null;
        }
        final Term called = w.calls.callExpr(j, (MethodInsnNode) w.m.instructions.get(j));
        return Receivers.onParameters(called, 0) || BodyPaths.mentionsBody(called) ? called : null;
    }

    private boolean isCallWithArguments(final int j) {
        final AbstractInsnNode in = w.m.instructions.get(j);
        return w.flow.isLive(j) && in instanceof MethodInsnNode
                && Type.getArgumentTypes(((MethodInsnNode) in).desc).length > 0;
    }

    private static List<List<Condition>> product(final List<List<Condition>> before, final Set<Condition> ways) {
        return before.stream()
                .flatMap(conj -> ways.stream().map(way -> with(conj, way)))
                .collect(Collectors.toList());
    }

    private static List<Condition> with(final List<Condition> conj, final Condition way) {
        final List<Condition> c = new ArrayList<>(conj);
        c.add(way);
        return c;
    }
}
