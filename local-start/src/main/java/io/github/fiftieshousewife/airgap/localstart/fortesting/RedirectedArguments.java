package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings.RedirectedSettings;
import io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings.SettingHolding;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The settings the component written for testing gives each database whose address the application builds from a
 * host, its host the stand-in's own, as a Spring Boot application's arguments. A start given them stores what a test's
 * start stores, such as a tenant's database host written into a table at each start, so the second start finds those
 * columns set afresh.
 */
public final class RedirectedArguments {

    private RedirectedArguments() {
    }

    /**
     * @param command the start's command, naming the application's main class and class path
     * @param root the build's root
     * @return the application's Spring settings files; none if the command names no main class
     * @throws IOException if the class path can't be read
     */
    public static List<Resource> springSettings(final List<String> command, final File root) throws IOException {
        return command == null || Places.mainClass(command) == null ? new ArrayList<>()
                : ClassPathResources.of(Places.of(command, root), SettingHolding::isSpringSettings);
    }

    /**
     * @param settings the loop's settings, with the systems it chose
     * @param files the application's Spring settings files
     * @param environment the start's environment, which a setting may be held in
     * @return {@code --<name>=<value>} for each such setting
     */
    public static List<String> of(final LocalStartSettings settings, final List<Resource> files,
            final Map<String, String> environment) {
        final List<String> arguments = new ArrayList<>();
        for (final ExternalSystem system : settings.getSystems()) {
            arguments.addAll(of(system, SettingHolding.of(system, files, environment)));
        }
        return arguments;
    }

    private static List<String> of(final ExternalSystem system, final Map<String, String> held) {
        final List<String> arguments = new ArrayList<>();
        if (isRedirected(system, held)) {
            RedirectedSettings.settings(system, held).forEach((name, value) -> arguments.add("--" + name + "="
                    + value));
        }
        return arguments;
    }

    // Whether the component written for testing redirects the system, as TestSettings decides: a database in H2 in
    // its dialect, not kept refused, whose address a setting holds as a host
    private static boolean isRedirected(final ExternalSystem system, final Map<String, String> held) {
        return DialectStandIns.APPROACH.equals(system.getApproach()) && !system.isKeptRefused() && !held.isEmpty()
                && RedirectedSettings.isNeeded(system, held);
    }
}
