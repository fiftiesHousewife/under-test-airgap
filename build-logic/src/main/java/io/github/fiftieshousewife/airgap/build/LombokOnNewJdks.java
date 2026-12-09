package io.github.fiftieshousewife.airgap.build;

import java.util.Collections;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.Input;
import org.gradle.process.CommandLineArgumentProvider;

/**
 * Lombok reaches javac's internals through sun.misc.Unsafe, which a JDK from 24 on warns about on every compile. From
 * 23 on the JVM can be told the access is expected, but only as it starts, so javac runs in a process of its own, told
 * so when its JDK knows the option. The JDK is read only when javac starts, after each project has chosen it.
 */
public final class LombokOnNewJdks implements CommandLineArgumentProvider {

    private static final int FIRST_JDK_WITH_THE_OPTION = 23;

    private final Provider<Integer> version;

    LombokOnNewJdks(final Provider<Integer> version) {
        this.version = version;
    }

    /** @return the version of the JDK javac runs on */
    @Input
    public Provider<Integer> getVersion() {
        return version;
    }

    @Override
    public Iterable<String> asArguments() {
        return version.get() >= FIRST_JDK_WITH_THE_OPTION
                ? Collections.singletonList("--sun-misc-unsafe-memory-access=allow") : Collections.emptyList();
    }
}
