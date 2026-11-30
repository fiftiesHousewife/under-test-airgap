package io.github.fiftieshousewife.airgap.junit;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.experimental.categories.Category;
import org.junit.runner.Description;
import org.junit.runner.notification.RunListener;

/**
 * Tells the agent which test is running, for JUnit 3 and 4 tests run by JUnit 4 itself rather than on the JUnit
 * Platform, as Surefire's JUnit 4 provider runs them, so the report names the test behind each call. JUnit 4 has no
 * service loader for listeners: the build names this one, as the airgap Maven extension does with Surefire's
 * {@code listener} property. Each test is allowed what the {@link AllowCalls} on its class, its base classes and the
 * classes it is nested in allow.
 */
public final class AirgapRunListener extends RunListener {

    @Override
    public void testStarted(final Description test) {
        GateBridge.agent().enterTest(name(test), categories(test));
        GateBridge.agent().allow(Allowances.of(test.getTestClass()));
    }

    @Override
    public void testFinished(final Description test) {
        GateBridge.agent().leaveTest();
    }

    // JUnit 4's categories on the test method and its class, by class name, as the JUnit Platform names them as tags.
    static List<String> categories(final Description test) {
        final Set<String> tags = new TreeSet<>();
        addCategories(tags, test.getAnnotation(Category.class));
        if (test.getTestClass() != null) {
            addCategories(tags, test.getTestClass().getAnnotation(Category.class));
        }
        return new ArrayList<>(tags);
    }

    private static void addCategories(final Set<String> tags, final Category category) {
        if (category != null) {
            for (final Class<?> each : category.value()) {
                tags.add(each.getName());
            }
        }
    }

    // Returns the test as class.method, or its display name when JUnit gives no method
    static String name(final Description test) {
        return test.getMethodName() == null ? test.getDisplayName() : test.getClassName() + "." + test.getMethodName();
    }
}
