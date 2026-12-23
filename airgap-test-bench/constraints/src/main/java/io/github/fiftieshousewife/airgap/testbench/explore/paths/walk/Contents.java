package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// What each array or collection made in a method holds, and where each element was added; a list a check asks the
// size of is taken as a list of errors, and each add to it as an error site
final class Contents {

    private static final Set<String> ADDS = new HashSet<>(Arrays.asList("add", "addLast", "addFirst", "offer", "push"));

    private final MethodWalk w;
    private final Map<Made, List<Term>> held = new HashMap<>();
    private final Map<Made, List<List<Integer>>> addedAt = new HashMap<>();
    private final Set<Made> overfull = new HashSet<>();
    private boolean known;

    Contents(final MethodWalk w) {
        this.w = w;
    }

    void read() {
        for (int i = 0; i < w.m.instructions.size(); i++) {
            readAt(i);
        }
        known = true;
    }

    Term collection(final Made made, final AbstractInsnNode created) {
        final List<Term> elements = known && !overfull.contains(made) ? held.get(made) : null;
        if (elements == null) {
            return created == null ? made : new Constructed(w).of(made, created);
        }
        return new Collected(made, w.values.gated(elements, addedAt.get(made)));
    }

    void accumulators() {
        final Map<Term, Term> lists = errorLists();
        for (int i = 0; !lists.isEmpty() && i < w.m.instructions.size(); i++) {
            if (w.flow.isLive(i) && isAdd(w.m.instructions.get(i))) {
                addedTo(i, (MethodInsnNode) w.m.instructions.get(i), lists);
            }
        }
    }

    private Map<Term, Term> errorLists() {
        final Map<Term, Term> lists = new HashMap<>();
        for (final PathTo p : new ArrayList<>(w.paths)) {
            p.getConditions()
                    .stream()
                    .filter(Contents::asksSize)
                    .forEach(c -> lists.putIfAbsent(((CallTo) c.getLeft()).getReceiver(), p.getSite().getCode()));
        }
        return lists;
    }

    private void readAt(final int i) {
        if (!w.flow.isLive(i)) {
            return;
        }
        final AbstractInsnNode in = w.m.instructions.get(i);
        if (in.getOpcode() == Opcodes.AASTORE) {
            storedInArray(i);
        } else if (in instanceof MethodInsnNode) {
            added(i, (MethodInsnNode) in);
        }
    }

    private void storedInArray(final int i) {
        final Term array = w.values.top(i, 2);
        if (array instanceof Made) {
            hold((Made) array, w.values.top(i, 0), i);
        }
    }

    private void added(final int i, final MethodInsnNode mi) {
        if (!ADDS.contains(mi.name) || mi.owner.startsWith("com/google/gson")) {
            return;
        }
        final List<Term> as = w.values.args(i, mi.desc);
        final Made made = as.isEmpty() ? null : Constants.madeBy(w.values.top(i, as.size()));
        if (made != null) {
            hold(made, as.get(as.size() - 1), i);
        }
    }

    private void hold(final Made made, final Term value, final int at) {
        if (overfull.contains(made)) {
            return;
        }
        final List<Term> elements = held.computeIfAbsent(made, ignoredK -> new ArrayList<>());
        final List<List<Integer>> where = addedAt.computeIfAbsent(made, ignoredK -> new ArrayList<>());
        final int k = elements.indexOf(value);
        if (k >= 0) {
            where.get(k).add(at);
        } else if (!(value instanceof Const) && elements.size() >= w.g.limits.getElementsHeld()) {
            w.reached("elementsHeld", w.g.limits.getElementsHeld(), "a list's or map's elements are unknown");
            overfull.add(made);
            held.remove(made);
            addedAt.remove(made);
        } else {
            elements.add(value);
            where.add(new ArrayList<>(Collections.singletonList(at)));
        }
    }

    private static boolean asksSize(final Condition c) {
        if (!(c.getLeft() instanceof CallTo)) {
            return false;
        }
        final CallTo call = (CallTo) c.getLeft();
        final boolean size = "isEmpty".equals(call.getName()) || "size".equals(call.getName());
        return size && (Constants.madeBy(call.getReceiver()) != null || call.getReceiver() instanceof Collected);
    }

    private static boolean isAdd(final AbstractInsnNode in) {
        return in instanceof MethodInsnNode && ((MethodInsnNode) in).name.startsWith("add");
    }

    private void addedTo(final int i, final MethodInsnNode mi, final Map<Term, Term> lists) {
        final List<Term> as = w.values.args(i, mi.desc);
        final Term list = w.values.top(i, as.size());
        if (lists.containsKey(list)) {
            w.sites.addSite(i, w.sites.at(i).kind("add to the error list").code(lists.get(list)).arguments(as));
        }
    }
}
