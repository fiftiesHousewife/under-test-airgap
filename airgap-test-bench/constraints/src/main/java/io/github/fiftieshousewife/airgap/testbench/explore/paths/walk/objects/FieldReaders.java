package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * Whether every method of the application that can read a static field, but its class's static initializer, only
 * reads the object it holds (see {@link ObjectUses}): for a private field, the methods of its class and the classes
 * nested with it; for a field of the package, the package's; for any other, every class's. A class is read only where
 * its bytes hold the field's name; a method that can't be read may change the object.
 */
public final class FieldReaders {

    private final ClassIndex classes;

    public FieldReaders(final ClassIndex classes) {
        this.classes = classes;
    }

    /** @param access the field's access flags, which say which classes can read it */
    public boolean onlyRead(final FieldInsnNode field, final int access) {
        return scope(field.owner, access)
                .filter(c -> classes.mentions(c, field.name))
                .map(classes::node)
                .filter(Objects::nonNull)
                .allMatch(c -> c.methods.stream().allMatch(m -> onlyReads(c, m, field)));
    }

    private Stream<String> scope(final String owner, final int access) {
        if ((access & Opcodes.ACC_PRIVATE) != 0) {
            return classes.names().stream().filter(n -> isNestedWith(n, owner));
        }
        if ((access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) == 0) {
            return classes.names().stream().filter(n -> isInPackageOf(n, owner));
        }
        return classes.names().stream();
    }

    private static boolean isNestedWith(final String name, final String owner) {
        final String top = owner.contains("$") ? owner.substring(0, owner.indexOf('$')) : owner;
        return name.equals(top) || name.startsWith(top + "$");
    }

    private static boolean isInPackageOf(final String name, final String owner) {
        final String inPackage = owner.substring(0, owner.lastIndexOf('/') + 1);
        return name.startsWith(inPackage) && name.indexOf('/', inPackage.length()) < 0;
    }

    private boolean onlyReads(final ClassNode c, final MethodNode m, final FieldInsnNode field) {
        final Set<Integer> reads = IntStream.range(0, m.instructions.size())
                .filter(i -> isRead(m.instructions.get(i), field))
                .boxed()
                .collect(Collectors.toSet());
        if (reads.isEmpty() || c.name.equals(field.owner) && "<clinit>".equals(m.name)) {
            return true;
        }
        final Flow flow = new Flow(m);
        try {
            flow.analyse(c.name, false);
        } catch (AnalyzerException unread) {
            return false;
        }
        return !new ObjectUses(classes, flow).changes(reads, Collections.emptySet());
    }

    // A read of the field by its name and type, through whichever class names it, as a subclass or a class that
    // implements an interface reads it through its own name; a field of another class with the same name and type is
    // taken as read too
    private static boolean isRead(final AbstractInsnNode in, final FieldInsnNode field) {
        return in.getOpcode() == Opcodes.GETSTATIC && ((FieldInsnNode) in).name.equals(field.name)
                && ((FieldInsnNode) in).desc.equals(field.desc);
    }
}
