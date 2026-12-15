package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

// The walk from a check's call through the entity's own methods, on classes made for each case
class GuardReadsTest {

    private final Map<String, byte[]> classes = new HashMap<>();

    private static MethodNode method(final String name, final String descriptor) {
        return new MethodNode(Opcodes.ACC_PUBLIC, name, descriptor, null, null);
    }

    private static ClassNode type(final String name) {
        final ClassNode node = new ClassNode();
        node.version = Opcodes.V1_8;
        node.access = Opcodes.ACC_PUBLIC;
        node.name = name;
        node.superName = "java/lang/Object";
        return node;
    }

    private static void column(final ClassNode entity, final String field, final String column) {
        final FieldNode node = new FieldNode(Opcodes.ACC_PRIVATE, field, "Ljava/lang/Integer;", null, null);
        node.visitAnnotation("Ljakarta/persistence/Column;", true).visit("name", column);
        entity.fields.add(node);
    }

    private void keep(final ClassNode node) {
        final ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        classes.put(node.name + ".class", writer.toByteArray());
    }

    private static void reads(final MethodNode method, final String owner, final String field) {
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, owner, field, "Ljava/lang/Integer;"));
    }

    // A call to a method taking nothing, named as owner.name
    private static void calls(final MethodNode method, final int opcode, final String called) {
        final int dot = called.lastIndexOf('.');
        method.instructions.add(new MethodInsnNode(opcode, called.substring(0, dot), called.substring(dot + 1), "()Z",
                false));
    }

    private Optional<Guard> guard(final String owner, final String name) {
        return new GuardReads(new ClassFiles(path -> Optional.ofNullable(classes.get(path)))).of(new GuardSite(
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, name, "()Z", false), false));
    }

    @Test
    void readsTheFieldsOfTheEntityItsOwnMethodsReadFromTheOneCalled() {
        final ClassNode entity = type("a/Client");
        final MethodNode notActive = method("isNotActive", "()Z");
        calls(notActive, Opcodes.INVOKEVIRTUAL, "a/Client.isActive");
        final MethodNode active = method("isActive", "()Z");
        reads(active, "a/Client", "status");
        final MethodNode other = method("isClosed", "()Z");
        reads(other, "a/Client", "closedOn");
        entity.methods.add(notActive);
        entity.methods.add(active);
        entity.methods.add(other);
        column(entity, "status", "status_enum");
        column(entity, "closedOn", "closed_on");
        keep(entity);

        assertThat(guard("a/Client", "isNotActive")).hasValueSatisfying(guard -> assertAll(
                () -> assertThat(guard.getEntity()).isEqualTo("a.Client"),
                () -> assertThat(guard.getColumns()).containsOnlyKeys("status"),
                () -> assertThat(guard.getMethod()).isEqualTo("isNotActive"),
                () -> assertThat(guard.getDescriptor()).isEqualTo("()Z")));
    }

    @Test
    void readsTheConstantsOfTheStaticInitialiserOfAnotherClassItCallsButNotOfTheJdk() {
        final ClassNode entity = type("a/Client");
        final MethodNode active = method("isActive", "()Z");
        calls(active, Opcodes.INVOKESTATIC, "a/ClientStatus.fromInt");
        calls(active, Opcodes.INVOKEVIRTUAL, "java/lang/Integer.equals");
        active.instructions.add(new IntInsnNode(Opcodes.BIPUSH, 7));
        entity.methods.add(active);
        keep(entity);
        final ClassNode status = type("a/ClientStatus");
        final MethodNode initial = method("<clinit>", "()V");
        initial.instructions.add(new IntInsnNode(Opcodes.SIPUSH, 300));
        initial.instructions.add(new InsnNode(Opcodes.RETURN));
        status.methods.add(initial);
        keep(status);

        assertThat(guard("a/Client", "isActive").map(Guard::getCandidates)).contains(Arrays.asList(7, 300));
    }

    @Test
    void readsNoFieldOfAnotherClass() {
        final ClassNode entity = type("a/Client");
        final MethodNode active = method("isActive", "()Z");
        reads(active, "a/Office", "status");
        entity.methods.add(active);
        column(entity, "status", "status_enum");
        keep(entity);

        assertThat(guard("a/Client", "isActive").map(Guard::getColumns)).contains(Collections.emptyMap());
    }

    @Test
    void walksAMethodThatCallsItselfOnce() {
        final ClassNode entity = type("a/Client");
        final MethodNode active = method("isActive", "()Z");
        calls(active, Opcodes.INVOKEVIRTUAL, "a/Client.isActive");
        entity.methods.add(active);
        keep(entity);

        assertThat(guard("a/Client", "isActive")).isPresent();
    }

    @Test
    void readsNothingWhenTheEntityIsNotOnTheClassPath() {
        assertThat(guard("a/Missing", "isActive")).isEmpty();
    }
}
