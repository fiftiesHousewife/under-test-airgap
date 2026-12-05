package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Spring profiles a start runs with, as Spring finds them: an argument ({@code --spring.profiles.active=a,b} or
 * {@code -Dspring.profiles.active=a,b}), the {@code SPRING_PROFILES_ACTIVE} environment variable, or
 * {@code spring.profiles.active} in the application's own {@code application.properties} or {@code application.yml},
 * the first of those that names any winning, as Spring's order of its settings has it.
 * A profile's settings file ({@code application-<profile>.properties}, {@code .yml} or {@code .yaml}) counts only when
 * its profile is active.
 */
public final class Profiles {

    private static final Pattern SPRING_SETTINGS = Pattern.compile("(?:.*/)?application\\.(?:properties|ya?ml)");
    private static final Pattern ARGUMENT = Pattern.compile("^-{1,2}D?spring\\.profiles\\.active=(.*)$");
    private static final Pattern SETTING = Pattern.compile("(?m)^\\s*spring\\.profiles\\.active\\s*[=:]\\s*(\\S+)");
    private static final Pattern PROFILE_FILE = Pattern.compile(
            "(?:^|/)application-([\\w.-]+)\\.(?:properties|ya?ml)$");

    private final Set<String> active = new LinkedHashSet<>();

    private Profiles() {
    }

    /**
     * @param command the start's command
     * @param environment the start's environment
     * @param files the application's settings files
     * @return the profiles active in it
     */
    public static Profiles of(final List<String> command, final Map<String, String> environment,
            final List<Resource> files) {
        final Profiles profiles = new Profiles();
        command.stream().map(ARGUMENT::matcher).filter(Matcher::matches).forEach(each -> profiles.add(each.group(1)));
        if (profiles.active.isEmpty()) {
            profiles.add(environment.get("SPRING_PROFILES_ACTIVE"));
        }
        if (profiles.active.isEmpty()) {
            files.stream().filter(Profiles::isSettings).map(file -> SETTING.matcher(file.getText()))
                    .filter(Matcher::find).forEach(each -> profiles.add(each.group(1)));
        }
        return profiles;
    }

    /**
     * @param file one of the application's files
     * @return whether it is the application's own settings file, {@code application.properties} or {@code .yml}
     */
    public static boolean isSettings(final Resource file) {
        return SPRING_SETTINGS.matcher(file.getName()).matches();
    }

    /** @param profile a profile's name @return whether it is active */
    public boolean isActive(final String profile) {
        return active.contains(profile);
    }

    private void add(final String names) {
        if (names != null) {
            Arrays.stream(names.split(",")).map(String::trim).filter(name -> !name.isEmpty()).forEach(active::add);
        }
    }

    /**
     * @param file a file's path in its place
     * @return whether it counts: it isn't a profile's settings file, or its profile is active
     */
    public boolean counts(final String file) {
        final Matcher profile = PROFILE_FILE.matcher(file);
        return !profile.find() || active.contains(profile.group(1));
    }
}
