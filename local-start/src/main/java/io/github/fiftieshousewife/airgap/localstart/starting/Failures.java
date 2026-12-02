package io.github.fiftieshousewife.airgap.localstart.starting;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

// What a start's output shows a person when the loop stops: Spring Boot's own diagnosis ("APPLICATION FAILED TO
// START", with its description, reason and action), or else its exceptions, the root cause ("Caused by") last, or
// else its last lines; and where its whole output is.
final class Failures {

    private static final int MOST_EXCEPTIONS = 8;
    private static final int TAIL = 20;
    private static final String SPRING_BOOT_FAILED = "APPLICATION FAILED TO START";
    private static final Pattern EXCEPTION = Pattern.compile("^(Caused by: )?[\\w.$]+(Exception|Error)\\b.*");

    private Failures() {
    }

    // all: every line the start wrote
    // log: where they were written, or null
    // Returns the lines to show
    static List<String> shown(final List<String> all, final File log) {
        final List<String> shown = springBootsDiagnosis(all);
        if (shown.isEmpty()) {
            shown.addAll(exceptionsOrTail(all));
        }
        if (log != null) {
            shown.add("(the whole output is in " + log + ")");
        }
        return shown;
    }

    private static List<String> springBootsDiagnosis(final List<String> all) {
        final int start = all.indexOf(SPRING_BOOT_FAILED);
        final List<String> diagnosis = new ArrayList<>();
        if (start >= 0) {
            all.subList(start + 1, all.size()).stream().map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("*")).limit(TAIL).forEach(diagnosis::add);
        }
        return diagnosis;
    }

    private static List<String> exceptionsOrTail(final List<String> all) {
        final Set<String> exceptions = new LinkedHashSet<>();
        for (final String line : all) {
            if (EXCEPTION.matcher(line.trim()).matches()) {
                exceptions.remove(line.trim());
                exceptions.add(line.trim());
            }
        }
        return exceptions.isEmpty() ? all.subList(Math.max(0, all.size() - TAIL), all.size())
                : new ArrayList<>(exceptions).subList(Math.max(0, exceptions.size() - MOST_EXCEPTIONS),
                        exceptions.size());
    }
}
