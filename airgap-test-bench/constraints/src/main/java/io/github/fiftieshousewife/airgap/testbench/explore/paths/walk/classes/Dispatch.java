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
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The methods a call may run. A static call, or a call of a constructor, a private method or a superclass's method,
 * runs the one the class or a superclass declares. Another runs that one or any override of it in a subclass. Of
 * several, those the endpoint's requests were recorded entering; where they entered none, as where they failed before
 * the call, all of a few, and of many, those whose annotations' text the request's handler loads.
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
    public List<MethodRef> targetsOf(final MethodInsnNode call) {
        final boolean exact = call.getOpcode() == Opcodes.INVOKESTATIC || call.getOpcode() == Opcodes.INVOKESPECIAL;
        return exact ? declared(call.owner, call.name, call.desc) : targets(call.owner, call.name, call.desc);
    }

    /** @return each method a call on an object of the class may run, as its class, name and descriptor */
    public List<MethodRef> targets(final String owner, final String name, final String desc) {
        final List<String> types = new ArrayList<>();
        final String declared = declaring(owner, name, desc);
        if (declared != null) {
            types.add(declared);
        }
        types.addAll(implementations(owner, name, desc));
        return chosen(types, name, desc).stream()
                .map(t -> new MethodRef(t, name, desc))
                .collect(Collectors.toList());
    }

    private List<MethodRef> declared(final String owner, final String name, final String desc) {
        final String declared = declaring(owner, name, desc);
        return declared == null ? Collections.emptyList()
                : Collections.singletonList(new MethodRef(declared, name, desc));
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
                if (isOverride(classes.method(t, name, desc))) {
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

    private static boolean isOverride(final MethodNode m) {
        return isConcrete(m) && (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0;
    }

    ClassIndex classIndex() {
        return classes;
    }
}
