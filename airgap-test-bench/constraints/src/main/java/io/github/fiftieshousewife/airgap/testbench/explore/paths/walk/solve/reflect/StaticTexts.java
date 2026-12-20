package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// A static collection of texts read from the class's static initializer, where its class cannot be loaded: the text
// constants put into it since the last other field was set or the last call outside java.util
final class StaticTexts {

    private static final Set<String> COLLECTIONS =
            new HashSet<>(Arrays.asList("Ljava/util/Set;", "Ljava/util/List;", "Ljava/util/Collection;"));

    private StaticTexts() {
    }

    static Object of(final Walker walker, final StaticRead read) {
        final MethodNode clinit = walker.method(read.getOwner(), "<clinit>", "()V");
        if (clinit == null) {
            return Outcomes.UNKNOWN;
        }
        final Scan scan = new Scan(read);
        for (final AbstractInsnNode in : clinit.instructions) {
            final Object found = scan.step(in);
            if (found != null) {
                return found;
            }
        }
        return Outcomes.UNKNOWN;
    }

    // The texts loaded since the last field was set or the last call that could have used them
    private static final class Scan {
        private final StaticRead read;
        private Set<String> texts = new LinkedHashSet<>();

        Scan(final StaticRead read) {
            this.read = read;
        }

        Object step(final AbstractInsnNode in) {
            if (in instanceof FieldInsnNode && in.getOpcode() == Opcodes.PUTSTATIC) {
                return put((FieldInsnNode) in);
            }
            if (isText(in)) {
                texts.add((String) ((LdcInsnNode) in).cst);
            } else if (endsTexts(in)) {
                texts = new LinkedHashSet<>();
            }
            return null;
        }

        private Object put(final FieldInsnNode f) {
            if (f.name.equals(read.getField()) && f.owner.equals(read.getOwner())) {
                return asCollection(f.desc, texts);
            }
            texts = new LinkedHashSet<>();
            return null;
        }
    }

    private static boolean isText(final AbstractInsnNode in) {
        return in instanceof LdcInsnNode && ((LdcInsnNode) in).cst instanceof String;
    }

    private static Object asCollection(final String desc, final Set<String> texts) {
        if (!COLLECTIONS.contains(desc) || texts.isEmpty()) {
            return Outcomes.UNKNOWN;
        }
        return "Ljava/util/List;".equals(desc) ? new ArrayList<>(texts) : texts;
    }

    private static boolean endsTexts(final AbstractInsnNode in) {
        return in instanceof MethodInsnNode
                && !((MethodInsnNode) in).owner.startsWith("java/util/")
                && !"<init>".equals(((MethodInsnNode) in).name);
    }
}
