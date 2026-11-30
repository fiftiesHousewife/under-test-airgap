package io.github.fiftieshousewife.airgap.gradle;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import javax.inject.Inject;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * The {@code airgap { }} block: the agent's settings for every guarded task in the project. Each one becomes a setting
 * on the agent's command line; see the README's settings table.
 */
@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "Gradle reads and sets these properties through the getters, so they return the live objects")
public class AirgapExtension {

    private final Property<String> mode;
    private final ListProperty<String> allow;
    private final ListProperty<String> packages;
    private final Property<Boolean> guardJavaExec;

    /**
     * Created by Gradle.
     *
     * @param objects Gradle's factory for properties
     */
    @Inject
    public AirgapExtension(final ObjectFactory objects) {
        mode = objects.property(String.class);
        allow = objects.listProperty(String.class);
        packages = objects.listProperty(String.class);
        guardJavaExec = objects.property(Boolean.class).convention(true);
    }

    /**
     * @return {@code refuse}, {@code report} or {@code off}; if it isn't set, the {@code mode} in
     *     {@code testing/airgap.yaml}, or else {@code refuse}
     */
    public Property<String> getMode() {
        return mode;
    }

    /**
     * @return the stand-ins to allow, besides those in {@code testing/airgap.yaml}: {@code host}, {@code host:port},
     *     {@code process:name} or {@code native:name}
     */
    public ListProperty<String> getAllow() {
        return allow;
    }

    /** @return package prefixes of the project's own code, so the report names the line that made each call */
    public ListProperty<String> getPackages() {
        return packages;
    }

    /**
     * @return whether {@code JavaExec} tasks, such as {@code run} and Spring Boot's {@code bootRun}, start with the
     *     agent too: {@code true} by default; {@code false} starts them as usual, while tests stay guarded
     */
    public Property<Boolean> getGuardJavaExec() {
        return guardJavaExec;
    }
}
