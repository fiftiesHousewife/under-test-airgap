package io.github.fiftieshousewife.airgap.junit;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.TestSource;
import org.junit.platform.engine.TestTag;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.engine.support.descriptor.ClasspathResourceSource;
import org.junit.platform.engine.support.descriptor.FilePosition;
import org.junit.platform.engine.support.descriptor.FileSource;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;

/**
 * Tells the agent which test is running, so the report names the test behind each call. Registered automatically
 * through Java's service loader: putting the jar on the test classpath is enough. JUnit 4 tests run on the Vintage
 * engine are named the same way.
 *
 * <p>A test from a file, such as a Cucumber scenario run by Cucumber's engine, is named by the file, its line and
 * its name. Each test carries its tags, and those of the class or feature it is in.</p>
 *
 * <p>A test class is a scope of its own, so calls made while it is set up (BeforeAll, its constructor, Spring's
 * start-up) or torn down are named by the class, and allowed what the {@link AllowCalls} on the class, its base
 * classes and the classes it is nested in allow. Each of its tests is allowed the same.</p>
 */
public final class AirgapListener implements TestExecutionListener {

    private static final Pattern ENGINE_ROOT = Pattern.compile("\\[engine:[^\\]]*\\]$");

    private volatile Function<TestIdentifier, Optional<TestIdentifier>> parents = test -> Optional.empty();

    @Override
    public void testPlanExecutionStarted(final TestPlan testPlan) {
        parents = testPlan::getParent;
    }

    @Override
    public void executionStarted(final TestIdentifier test) {
        final TestSource source = test.getSource().orElse(null);
        if (test.isTest()) {
            GateBridge.agent().enterTest(name(test), tags(test));
            if (source instanceof MethodSource) {
                GateBridge.agent().allow(Allowances.of(load(((MethodSource) source).getClassName())));
            }
        } else if (isTestClass(test)) {
            final ClassSource testClass = (ClassSource) source;
            GateBridge.agent().enterTest(testClass.getClassName(), tags(test));
            GateBridge.agent().allow(Allowances.of(load(testClass.getClassName())));
        }
    }

    @Override
    public void executionFinished(final TestIdentifier test, final TestExecutionResult result) {
        if (test.isTest() || isTestClass(test)) {
            GateBridge.agent().leaveTest();
        }
    }

    // A container from a class, but not an engine's own root, which some engines, such as Cucumber's, give their own
    // class as its source: calls in a suite's set-up then name the suite's class, not the engine's.
    static boolean isTestClass(final TestIdentifier test) {
        return test.getSource().orElse(null) instanceof ClassSource && !ENGINE_ROOT.matcher(test.getUniqueId()).find();
    }

    static String name(final TestIdentifier test) {
        final TestSource source = test.getSource().orElse(null);
        if (source instanceof MethodSource) {
            final MethodSource method = (MethodSource) source;
            return method.getClassName() + "." + method.getMethodName();
        }
        return located(source, test.getDisplayName());
    }

    // A test from a file, such as a Cucumber scenario: the file, the line and the name, as in
    // "features/orders.feature:12 Placing an order".
    private static String located(final TestSource source, final String name) {
        if (source instanceof ClasspathResourceSource) {
            final ClasspathResourceSource resource = (ClasspathResourceSource) source;
            return resource.getClasspathResourceName() + line(resource.getPosition()) + " " + name;
        }
        if (source instanceof FileSource) {
            final FileSource file = (FileSource) source;
            return file.getFile().getPath() + line(file.getPosition()) + " " + name;
        }
        return name;
    }

    private static String line(final Optional<FilePosition> position) {
        return position.map(at -> ":" + at.getLine()).orElse("");
    }

    // Every tag the test has: its own, and those of the classes, features or other containers it is in.
    List<String> tags(final TestIdentifier test) {
        final Set<String> tags = new TreeSet<>();
        for (TestIdentifier each = test; each != null; each = parent(each)) {
            for (final TestTag tag : each.getTags()) {
                tags.add(tag.getName());
            }
        }
        return new ArrayList<>(tags);
    }

    private TestIdentifier parent(final TestIdentifier test) {
        return parents.apply(test).orElse(null);
    }

    // The test class, as the engine loaded it, or null if it can't be loaded here.
    private static Class<?> load(final String className) {
        try {
            return ClassSource.from(className).getJavaClass();
        } catch (RuntimeException | LinkageError notHere) {
            return null;
        }
    }
}
