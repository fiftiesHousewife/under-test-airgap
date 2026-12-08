package io.github.fiftieshousewife.airgap.gradle;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.testing.Test;

// characterizationTest passes with no tests: before the explorer writes behaviours' tests, the source set holds only
// the component itself. Gradle 9 fails a test task that finds none in its sources, through failOnNoDiscoveredTests, a
// property older Gradles don't have, so it is set by its name.
final class NoTestsYet {

    private NoTestsYet() {
    }

    static void allowed(final Test test) {
        try {
            final Method failing = test.getClass().getMethod("getFailOnNoDiscoveredTests");
            setFalse((Property<?>) failing.invoke(test));
        } catch (NoSuchMethodException olderGradle) {
            return;
        } catch (IllegalAccessException | InvocationTargetException wrong) {
            throw new IllegalStateException("airgap: can't let characterizationTest pass with no tests", wrong);
        }
    }

    @SuppressWarnings("unchecked")
    private static void setFalse(final Property<?> property) {
        ((Property<Boolean>) property).set(Boolean.FALSE);
    }
}
