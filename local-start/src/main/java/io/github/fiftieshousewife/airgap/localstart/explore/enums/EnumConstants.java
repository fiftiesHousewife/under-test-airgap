package io.github.fiftieshousewife.airgap.localstart.explore.enums;

import io.github.fiftieshousewife.airgap.localstart.classfile.ClassFile;
import io.github.fiftieshousewife.airgap.localstart.classfile.JavaField;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The names of an enum's constants, in the order declared, read from its class file without loading the class, so
 * none of the application's code runs.
 */
public final class EnumConstants {

    private EnumConstants() {
    }

    /**
     * @param canonical the enum's canonical name, as the JDK's message names it, {@code a.b.Outer.Inner}
     * @param classFiles the bytes of a class file on the application's class path, by its path; empty if it isn't there
     * @return its constants' names; empty if no class of that name is on the class path, or the class isn't an enum
     */
    public static List<String> named(final String canonical, final Function<String, Optional<byte[]>> classFiles) {
        for (final String path : paths(canonical)) {
            final Optional<byte[]> found = classFiles.apply(path);
            if (found.isPresent()) {
                return in(found.get());
            }
        }
        return Collections.emptyList();
    }

    // The class files a canonical name may be in, each dot from the right in turn taken to be a nested class's
    static List<String> paths(final String canonical) {
        final List<String> parts = Arrays.asList(canonical.split("\\."));
        final List<String> paths = new ArrayList<>();
        for (int nested = 1; nested < parts.size(); nested++) {
            final int split = parts.size() - nested;
            paths.add(String.join("/", parts.subList(0, split)) + "/"
                    + String.join("$", parts.subList(split, parts.size())) + ".class");
        }
        return paths;
    }

    private static List<String> in(final byte[] bytes) {
        try {
            final ClassFile file = ClassFile.of(bytes);
            return file.isEnum() ? file.getFields().stream().filter(JavaField::isEnumConstant).map(JavaField::getName)
                    .collect(Collectors.toList()) : Collections.emptyList();
        } catch (IOException notAClassFile) {
            return Collections.emptyList();
        }
    }
}
