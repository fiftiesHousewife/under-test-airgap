package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.Collections;
import java.util.Map;

/**
 * Runs each recipe here, on the class loader given: in the JVM of its own the test bench starts on the application's
 * class path (see {@link MethodRunsProgram}), and in tests.
 */
public final class InProcessMethodRuns implements MethodRuns {

    private final Built built;

    /** @param loader the loader of the application's classes */
    public InProcessMethodRuns(final ClassLoader loader) {
        this.built = new Built(loader);
    }

    @Override
    public Map<String, Object> run(final Map<String, Object> recipe) {
        try {
            return Results.of(built.of(recipe, Object.class));
        } catch (MethodThrew threw) {
            return Collections.singletonMap("threw", threw.getMessage());
        } catch (RunFailed unrun) {
            return Collections.emptyMap();
        }
    }
}
