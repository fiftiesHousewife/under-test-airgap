package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Reference data an application keeps in code rather than in a table: the values a method's parameter must hold
 * because the method finds an enum's constant by comparing each one's column with it, as
 * {@code Arrays.stream(Type.values()).filter(each -> each.getId() == id)} does. Each constant is a row, and the
 * values are the column's, read from the arguments the enum's constants are built with.
 */
public final class CodeReferenceData {

    private static final String LAMBDAS = "java/lang/invoke/LambdaMetafactory";

    private CodeReferenceData() {
    }

    /**
     * @param classes the application's class files, the enum's among them
     * @param owner the class declaring the method, which holds the method's lambdas too
     * @param method a method a failure's frames passed through
     * @return the values each parameter, by its place from 0, is looked up among, in the order the enum declares them
     */
    public static Map<Integer, List<String>> byParameter(final ClassFiles classes, final ClassNode owner,
            final MethodNode method) {
        final Map<Integer, List<String>> found = new LinkedHashMap<>();
        final CapturedParameters captured = new CapturedParameters(owner.name, method);
        lookups(method).forEach(lookup -> lambda(owner, lookup).ifPresent(lambda -> {
            final String type = Type.getArgumentTypes(lambda.desc)[Type.getArgumentTypes(lambda.desc).length - 1]
                    .getInternalName();
            classes.named(type).flatMap(node -> EnumColumn.valuesFor(node, lambda)).filter(values -> !values.isEmpty())
                    .ifPresent(values -> captured.of(lookup).forEach(parameter -> found.putIfAbsent(parameter,
                            values)));
        }));
        return found;
    }

    // Each lambda a method makes after it calls an enum's values(), as a filter over its constants is
    private static List<InvokeDynamicInsnNode> lookups(final MethodNode method) {
        final List<AbstractInsnNode> code = Arrays.asList(method.instructions.toArray());
        final int first = code.stream().filter(CodeReferenceData::isValues).findFirst().map(code::indexOf).orElse(-1);
        return first < 0 ? Collections.emptyList() : code.subList(first, code.size()).stream()
                .filter(InvokeDynamicInsnNode.class::isInstance).map(InvokeDynamicInsnNode.class::cast)
                .filter(each -> LAMBDAS.equals(each.bsm.getOwner())).collect(Collectors.toList());
    }

    private static boolean isValues(final AbstractInsnNode each) {
        return each instanceof MethodInsnNode && each.getOpcode() == Opcodes.INVOKESTATIC
                && "values".equals(((MethodInsnNode) each).name)
                && ((MethodInsnNode) each).desc.startsWith("()[L");
    }

    // The lambda's own method in the class, if it takes an object last, as a predicate over the constants does
    private static Optional<MethodNode> lambda(final ClassNode owner, final InvokeDynamicInsnNode lookup) {
        return StreamSupport.stream(Arrays.spliterator(lookup.bsmArgs), false).filter(Handle.class::isInstance)
                .map(Handle.class::cast).filter(handle -> handle.getOwner().equals(owner.name)).findFirst()
                .flatMap(handle -> owner.methods.stream().filter(each -> each.name.equals(handle.getName())
                        && each.desc.equals(handle.getDesc())).findFirst())
                .filter(each -> Type.getArgumentTypes(each.desc).length > 0 && Type.getArgumentTypes(each.desc)[
                        Type.getArgumentTypes(each.desc).length - 1].getSort() == Type.OBJECT);
    }
}
