package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.classes.Hierarchy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

// The methods a call may run: the one the called class or its nearest superclass holds with code; else each
// implementation in the classes below it. Both are kept in the call graph cache, as one call is met many times
final class Targets {

    static final int MOST_UNCHOSEN = 3;
    private final ClassFiles classes;
    private final Hierarchy hierarchy;
    private final Map<Called, Optional<Called>> coded = new HashMap<>();
    private final Map<Called, List<Called>> implemented = new HashMap<>();
    private Set<String> constants = Collections.emptySet();

    Targets(final ClassFiles classes, final Hierarchy hierarchy) {
        this.classes = classes;
        this.hierarchy = hierarchy;
    }

    // Where a call has more than three implementations, as a command bus's handler does, only those whose
    // annotations' texts are all among the request's constants
    void chooseBy(final Set<String> requestConstants) {
        this.constants = requestConstants;
    }

    List<Called> of(final Called called) {
        final Optional<Called> above = coded.computeIfAbsent(called, this::codedAbove);
        if (above.isPresent()) {
            return Collections.singletonList(above.get());
        }
        final List<Called> found = implemented.computeIfAbsent(called, this::implementations);
        return found.size() > MOST_UNCHOSEN ? chosen(found) : found;
    }

    // The method the called class or its nearest superclass holds with code
    private Optional<Called> codedAbove(final Called called) {
        for (String type = called.getOwner(); type != null; type = hierarchy.superclassOf(type).orElse(null)) {
            if (hasCode(type, called)) {
                return Optional.of(called.on(type));
            }
        }
        return Optional.empty();
    }

    private List<Called> chosen(final List<Called> found) {
        return found.stream()
                .filter(each -> {
                    final Set<String> texts = hierarchy.annotationTextsOf(each.getOwner());
                    return !texts.isEmpty() && constants.containsAll(texts);
                })
                .collect(Collectors.toList());
    }

    Optional<MethodNode> method(final Called called) {
        return classes.named(called.getOwner()).flatMap(node -> codeOf(node, called));
    }

    private List<Called> implementations(final Called called) {
        final List<Called> found = new ArrayList<>();
        final Deque<String> left = new ArrayDeque<>(hierarchy.subtypesOf(called.getOwner()));
        final Set<String> seen = new HashSet<>();
        while (!left.isEmpty()) {
            final String type = left.poll();
            if (seen.add(type)) {
                left.addAll(hierarchy.subtypesOf(type));
                addIfCoded(found, called.on(type));
            }
        }
        return found;
    }

    private void addIfCoded(final List<Called> found, final Called called) {
        if (hasCode(called.getOwner(), called)) {
            found.add(called);
        }
    }

    private boolean hasCode(final String type, final Called called) {
        return classes.named(type).flatMap(node -> codeOf(node, called)).isPresent();
    }

    private static Optional<MethodNode> codeOf(final ClassNode node, final Called called) {
        return node.methods.stream().filter(each -> called.isOf(each) && (each.access & Opcodes.ACC_ABSTRACT) == 0)
                .findFirst();
    }
}
