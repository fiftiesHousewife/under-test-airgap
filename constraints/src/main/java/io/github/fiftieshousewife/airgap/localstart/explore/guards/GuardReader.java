package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * Reads, from the application's class files without loading them, the check an exception was thrown on: in the
 * method that threw it, the call returning true or false whose test jumps over making the exception, as
 * {@code if (client.isNotActive()) throw new ClientNotActiveException(id);} compiles. Nested checks are each read,
 * and the first, innermost out, whose fields are kept in columns is taken; a check on a value not returned by a call
 * reads nothing.
 */
public final class GuardReader {

    private final ClassFiles classFiles;

    public GuardReader(final Function<String, Optional<byte[]>> classFiles) {
        this.classFiles = new ClassFiles(classFiles);
    }

    /**
     * @param thrownAt the frame the exception was thrown at
     * @param exception the exception's binary name
     * @return the check, if the method that threw it holds one of the shape read
     */
    public Optional<Guard> of(final ThrownAt thrownAt, final String exception) {
        final Optional<ClassNode> node = classFiles.node(thrownAt.path());
        final Optional<MethodNode> method = node.flatMap(each -> method(each, thrownAt.getMethod()));
        final Optional<AbstractInsnNode> made = method.flatMap(each -> made(each, exception.replace('.', '/')));
        final Optional<Guard> compared = made.flatMap(at -> new Comparisons(classFiles)
                .before(node.get(), method.get(), at).stream().findFirst());
        return compared.isPresent() ? compared
                : guardOf(made.map(at -> sitesBefore(method.get(), at)).orElse(Collections.emptyList()));
    }

    /**
     * For a check that records a failure's code and lets another method throw for it, as a validator gathering its
     * failures does.
     *
     * @param thrownAt the frame the exception was thrown at
     * @param code the code the failure's message holds, such as not.a.valid.account
     * @return the check that keeps the code from being recorded, in the first method of the frame's class that
     *     loads it
     */
    public Optional<Guard> ofCode(final ThrownAt thrownAt, final String code) {
        return guardOf(classFiles.node(thrownAt.path()).flatMap(node -> node.methods.stream()
                .map(method -> CodeSites.of(method, code)).filter(sites -> !sites.isEmpty()).findFirst())
                .orElse(Collections.emptyList()));
    }

    // The first check that reads a column, else the first
    private Optional<Guard> guardOf(final List<GuardSite> sites) {
        final List<Guard> guards = sites.stream().map(site -> new GuardReads(classFiles).of(site))
                .filter(Optional::isPresent).map(Optional::get).collect(Collectors.toList());
        return guards.stream().filter(guard -> !guard.getColumns().isEmpty()).findFirst()
                .map(Optional::of).orElseGet(() -> guards.stream().findFirst());
    }

    private static Optional<MethodNode> method(final ClassNode node, final String name) {
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst();
    }

    // Where the exception is made; the checks before it keep it from being made
    private static Optional<AbstractInsnNode> made(final MethodNode method, final String exception) {
        for (final AbstractInsnNode each : method.instructions) {
            if (each.getOpcode() == Opcodes.NEW && ((TypeInsnNode) each).desc.equals(exception)) {
                return Optional.of(each);
            }
        }
        return Optional.empty();
    }

    // Every check that keeps the exception from being made: the call just before each test, before making it, that
    // jumps past it, innermost first, as nested ifs compile
    static List<GuardSite> sitesBefore(final MethodNode method, final AbstractInsnNode made) {
        final int at = method.instructions.indexOf(made);
        final List<GuardSite> sites = new ArrayList<>();
        for (AbstractInsnNode test = previous(made); test != null; test = previous(test)) {
            final AbstractInsnNode call = previous(test);
            if (isTest(test) && isCheck(call)
                    && method.instructions.indexOf(((JumpInsnNode) test).label) > at) {
                // IFEQ jumps past the throw when the call returns false, so false passes; IFNE the other way round
                sites.add(new GuardSite((MethodInsnNode) call, test.getOpcode() == Opcodes.IFNE));
            }
        }
        return sites;
    }

    static boolean isCheck(final AbstractInsnNode call) {
        return call instanceof MethodInsnNode && "()Z".equals(((MethodInsnNode) call).desc);
    }

    static boolean isTest(final AbstractInsnNode test) {
        return test != null && (test.getOpcode() == Opcodes.IFEQ || test.getOpcode() == Opcodes.IFNE);
    }

    static AbstractInsnNode previous(final AbstractInsnNode from) {
        AbstractInsnNode at = from.getPrevious();
        while (at != null && at.getOpcode() < 0) {
            at = at.getPrevious();
        }
        return at;
    }

    static ClassNode read(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES);
        return node;
    }
}
