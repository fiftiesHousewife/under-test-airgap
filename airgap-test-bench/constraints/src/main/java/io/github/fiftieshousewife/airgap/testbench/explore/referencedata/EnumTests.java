package io.github.fiftieshousewife.airgap.testbench.explore.referencedata;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * An enum's own test of which constant it is, such as {@code isRepaymentFrequency()} returning {@code this != YEARS},
 * read from its class file: the constants it is true for. Only a method that compares itself with the enum's
 * constants, and returns true or false by that alone, is read; and only where some constants pass and some don't,
 * and no constant has a body of its own.
 */
public final class EnumTests {

    private EnumTests() {
    }

    /**
     * @param classes the application's class files
     * @param type the enum's internal name, with slashes
     * @param signature the test's name and descriptor, such as {@code isOpen()Z}
     * @return the constants it returns true for; empty if the class isn't an enum, or the method does more than compare
     *     itself with its constants
     */
    public static Optional<List<String>> trueFor(final ClassFiles classes, final String type, final String signature) {
        final Optional<MethodNode> method = classes.named(type)
                .filter(node -> !hasConstantBodies(classes, node))
                .flatMap(node -> node.methods.stream()
                .filter(each -> signature.equals(each.name + each.desc))
                .findFirst());
        return EnumConstants.names(classes, type).flatMap(names -> method.flatMap(test -> trueFor(type, test, names)));
    }

    private static Optional<List<String>> trueFor(final String type, final MethodNode test, final List<String> names) {
        final List<String> found = new ArrayList<>();
        for (final String name : names) {
            final Optional<Boolean> result = new SelfComparison(type, test, names).resultFor(name);
            if (!result.isPresent()) {
                return Optional.empty();
            }
            result.filter(Boolean::booleanValue).ifPresent(ignored -> found.add(name));
        }
        return found.isEmpty() || found.size() == names.size() ? Optional.empty() : Optional.of(found);
    }

    // A constant with a body of its own, compiled as a class extending the enum, may override the test
    private static boolean hasConstantBodies(final ClassFiles classes, final ClassNode node) {
        return node.innerClasses.stream()
                .map(inner -> classes.named(inner.name))
                .anyMatch(inner -> inner.filter(each -> node.name.equals(each.superName)).isPresent());
    }
}
