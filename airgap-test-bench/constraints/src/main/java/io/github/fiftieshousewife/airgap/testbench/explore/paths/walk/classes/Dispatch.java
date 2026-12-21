package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;

/**
 * The methods a call may run: the one the class or a superclass declares, or else each implementation in a subtype.
 * Of several implementations, those the endpoint's requests were recorded entering; where they entered none, as where
 * they failed before the call, all of a few, and of many, those whose annotations' text the request's handler loads.
 */
public final class Dispatch {

    private static final int MOST_UNNAMED = 3;

    private final ClassIndex classes;
    private final RequestConstants requestConstants;
    private Set<MethodRef> recorded = Collections.emptySet();

    public Dispatch(final ClassIndex classes, final RequestConstants requestConstants) {
        this.classes = classes;
        this.requestConstants = requestConstants;
    }

    /** Holds the methods the endpoint's requests were recorded entering, for the endpoint read next. */
    public void entered(final Set<MethodRef> methods) {
        this.recorded = new HashSet<>(methods);
    }

    /** @return each method the call may run, as its class, name and descriptor */
    public List<MethodRef> targets(final String owner, final String name, final String desc) {
        final String declared = declaring(owner, name, desc);
        final List<String> types = declared != null
                ? Collections.singletonList(declared)
                : chosen(implementations(owner, name, desc), name, desc);
        return types.stream()
                .map(t -> new MethodRef(t, name, desc))
                .collect(Collectors.toList());
    }

    private String declaring(final String owner, final String name, final String desc) {
        for (String t = owner; t != null && classes.names().contains(t); t = classes.superOf(t)) {
            if (isConcrete(classes.method(t, name, desc))) {
                return t;
            }
        }
        return null;
    }

    private List<String> implementations(final String owner, final String name, final String desc) {
        final List<String> impls = new ArrayList<>();
        final Deque<String> todo = new ArrayDeque<>(classes.subtypesOf(owner));
        final Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            final String t = todo.poll();
            if (seen.add(t)) {
                if (isConcrete(classes.method(t, name, desc))) {
                    impls.add(t);
                }
                todo.addAll(classes.subtypesOf(t));
            }
        }
        return impls;
    }

    private List<String> chosen(final List<String> impls, final String name, final String desc) {
        final List<String> ran = impls.stream()
                .filter(t -> recorded.contains(new MethodRef(t, name, desc)))
                .collect(Collectors.toList());
        return ran.isEmpty() ? named(impls) : ran;
    }

    private List<String> named(final List<String> impls) {
        if (impls.size() <= MOST_UNNAMED) {
            return impls;
        }
        return impls.stream()
                .filter(t -> requestConstants.containsAll(classes.annotationValuesOf(t)))
                .collect(Collectors.toList());
    }

    private static boolean isConcrete(final MethodNode m) {
        return m != null && (m.access & Opcodes.ACC_ABSTRACT) == 0;
    }

    ClassIndex classIndex() {
        return classes;
    }
}
