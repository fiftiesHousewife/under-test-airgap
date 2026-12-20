package io.github.fiftieshousewife.airgap.build;

import java.lang.reflect.InvocationTargetException;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.provider.Property;

// java-conventions is not on build-logic's class path, so its extension's limit is set through its public getter
final class PackageSize {

    static final int MOST_CLASSES = 25;
    private static final String CONVENTIONS = "io.github.fiftieshousewife.java-conventions";

    private PackageSize() {
    }

    static void limit(final Project project) {
        project.getPluginManager().withPlugin(CONVENTIONS, ignored -> limitOf(project).set(MOST_CLASSES));
    }

    @SuppressWarnings("unchecked")
    private static Property<Integer> limitOf(final Project project) {
        final Object extension = project.getExtensions().getByName("underTest");
        try {
            return (Property<Integer>) extension.getClass().getMethod("getMaxClassesPerPackage").invoke(extension);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            throw new GradleException("java-conventions has no maxClassesPerPackage setting", e);
        }
    }
}
