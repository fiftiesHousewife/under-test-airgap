package io.github.fiftieshousewife.airgap.localstart.classpath;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The application's name, for the loop's lines about it, from its main class: the class's name without a word such as
 * Application, PetClinic from PetClinicApplication; or, when what is left is a word any application might use, as
 * ServerApplication leaves Server, its package's last part, Fineract from org.apache.fineract.
 */
public final class ApplicationName {

    private static final List<String> SUFFIXES = Arrays.asList("Application", "App", "Main", "Launcher", "Starter");
    private static final List<String> GENERIC = Arrays.asList("", "server", "web", "api", "boot", "spring", "service",
            "main", "app", "application", "launcher");

    private ApplicationName() {
    }

    /**
     * @param main the main class's full name, or null
     * @return its name, or "the application" when there is no main class
     */
    public static String of(final String main) {
        if (main == null || main.isEmpty()) {
            return "the application";
        }
        final int dot = main.lastIndexOf('.');
        final String name = withoutSuffix(main.substring(dot + 1));
        return GENERIC.contains(name.toLowerCase(Locale.ROOT)) && dot > 0
                ? ofPackage(main.substring(main.lastIndexOf('.', dot - 1) + 1, dot)) : name;
    }

    private static String ofPackage(final String part) {
        return Character.toUpperCase(part.charAt(0)) + part.substring(1);
    }

    // The class's name without its suffix, unless the suffix is all of it
    private static String withoutSuffix(final String name) {
        return SUFFIXES.stream().filter(suffix -> name.endsWith(suffix) && !name.equals(suffix)).findFirst()
                .map(suffix -> name.substring(0, name.length() - suffix.length())).orElse(name);
    }
}
