package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// What a method's instructions hold, read without analysing them: those on a line, the text a value is, where a call's
// arguments start on the stack, which parameter a local's slot holds, and the local a null's message names
final class Instructions {

    private static final Pattern NULL_LOCAL = Pattern.compile("because \"(?:<local(\\d+)>|([^\"<]+))\" is null");

    private Instructions() {
    }

    static List<AbstractInsnNode> onLine(final MethodNode method, final int line) {
        final List<AbstractInsnNode> on = new ArrayList<>();
        int current = -1;
        for (final AbstractInsnNode each : method.instructions) {
            if (each instanceof LineNumberNode) {
                current = ((LineNumberNode) each).line;
            } else if (current == line && each.getOpcode() >= 0) {
                on.add(each);
            }
        }
        return on;
    }

    // The instructions that feed the line: its own, and those of each line that last stored a local the line loads, as
    // a value read on one line and passed on the next is fed
    static List<AbstractInsnNode> feeding(final MethodNode method, final int line) {
        final Set<Integer> loaded = onLine(method, line).stream().filter(VarInsnNode.class::isInstance)
                .map(each -> ((VarInsnNode) each).var).collect(Collectors.toSet());
        final Map<Integer, Integer> storedOn = new HashMap<>();
        int current = -1;
        for (final AbstractInsnNode each : method.instructions) {
            current = each instanceof LineNumberNode ? ((LineNumberNode) each).line : current;
            if (current < line && isStoreOf(each, loaded)) {
                storedOn.put(((VarInsnNode) each).var, current);
            }
        }
        final List<AbstractInsnNode> fed = new ArrayList<>(onLine(method, line));
        new HashSet<>(storedOn.values()).forEach(stored -> fed.addAll(onLine(method, stored)));
        return fed;
    }

    private static boolean isStoreOf(final AbstractInsnNode each, final Set<Integer> locals) {
        return each.getOpcode() >= Opcodes.ISTORE && each.getOpcode() <= Opcodes.ASTORE
                && locals.contains(((VarInsnNode) each).var);
    }

    // The text a value is, if one constant made it; else empty
    static String text(final SourceValue value) {
        final AbstractInsnNode made = value.insns.size() == 1 ? value.insns.iterator().next() : null;
        return made instanceof LdcInsnNode && ((LdcInsnNode) made).cst instanceof String
                ? (String) ((LdcInsnNode) made).cst : "";
    }

    // Where the arguments of a call of the descriptor start on the frame's stack
    static int firstArgument(final Frame<SourceValue> frame, final String descriptor) {
        return frame.getStackSize() - Type.getArgumentTypes(descriptor).length;
    }

    static SourceValue top(final Frame<SourceValue> frame) {
        return frame.getStack(frame.getStackSize() - 1);
    }

    static boolean isLoad(final AbstractInsnNode made) {
        return made instanceof VarInsnNode && made.getOpcode() >= Opcodes.ILOAD && made.getOpcode() <= Opcodes.ALOAD;
    }

    // The parameter a local's slot holds when the method starts, from 0; -1 for this or a slot past them
    static int parameterAt(final MethodNode method, final int slot) {
        int next = (method.access & Opcodes.ACC_STATIC) == 0 ? 1 : 0;
        final Type[] parameters = Type.getArgumentTypes(method.desc);
        for (int index = 0; index < parameters.length; index++) {
            if (next == slot) {
                return index;
            }
            next += parameters[index].getSize();
        }
        return -1;
    }

    // The values that may have been the null a NullPointerException's message names, as the JDK writes it from Java 14:
    // those loaded from the local it names, by its name or, where the class keeps no names, by its slot; any value
    // where it names no local
    static Predicate<SourceValue> nulled(final MethodNode method, final String message) {
        final Optional<Integer> slot = slotNamed(method, message);
        return value -> !slot.isPresent() || value.insns.stream().anyMatch(made -> made.getOpcode() == Opcodes.ALOAD
                && ((VarInsnNode) made).var == slot.get());
    }

    static Optional<Integer> slotNamed(final MethodNode method, final String message) {
        final Matcher named = NULL_LOCAL.matcher(message == null ? "" : message);
        if (!named.find()) {
            return Optional.empty();
        }
        return named.group(1) != null ? Optional.of(Integer.valueOf(named.group(1)))
                : Optional.ofNullable(method.localVariables).flatMap(locals -> locals.stream()
                .filter(local -> local.name.equals(named.group(2))).map(local -> local.index).findFirst());
    }
}
