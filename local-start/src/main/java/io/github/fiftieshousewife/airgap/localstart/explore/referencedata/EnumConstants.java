package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

/**
 * An enum's constants, read from its class file: their names, or their places from 0, in the order it declares
 * them.
 */
public final class EnumConstants {

    private EnumConstants() {
    }

    /**
     * @param classes the application's class files
     * @param type the enum's internal name, with slashes
     * @return the constants' names; empty if the class isn't an enum on the class path, or has no constants
     */
    public static Optional<List<String>> names(final ClassFiles classes, final String type) {
        return classes.named(type).filter(EnumConstants::isEnum).map(node -> node.fields.stream()
                .filter(field -> (field.access & Opcodes.ACC_ENUM) != 0).map(field -> field.name)
                .collect(Collectors.toList())).filter(values -> !values.isEmpty());
    }

    /**
     * @param classes the application's class files
     * @param type the enum's internal name, with slashes
     * @return each constant's place from 0, as text; empty as {@link #names} is
     */
    public static Optional<List<String>> places(final ClassFiles classes, final String type) {
        return names(classes, type).map(names -> IntStream.range(0, names.size()).mapToObj(String::valueOf)
                .collect(Collectors.toList()));
    }

    private static boolean isEnum(final ClassNode node) {
        return (node.access & Opcodes.ACC_ENUM) != 0;
    }
}
