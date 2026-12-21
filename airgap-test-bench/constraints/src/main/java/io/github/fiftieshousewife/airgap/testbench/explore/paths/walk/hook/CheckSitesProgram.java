package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules.SiteCheck;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Checks each exception the agent recorded for the requests sent with an id that starts with a given text against the
 * sites in a rules file, and writes a line for each: the rule's site it reached, or that no rule holds it.
 */
public final class CheckSitesProgram {

    private CheckSitesProgram() {
    }

    /**
     * @param a the rules file, the agent's record of the exceptions requests met, the start of the requests' ids, and
     *     the file to write
     * @throws Exception if a file can't be read or written
     */
    @SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
            justification = "A program run by hand: it reads and writes the files its own arguments name; any failure"
                    + " ends it")
    public static void main(final String... a) throws Exception {
        final SiteCheck check = new SiteCheck(sitesOf(read(a[0])));
        final List<String> lines = Files.readAllLines(Paths.get(a[1]), StandardCharsets.UTF_8)
                .stream()
                .filter(line -> !line.isEmpty())
                .map(line -> (Map<?, ?>) JsonText.parse(line))
                .filter(thrown -> String.valueOf(thrown.get("id")).startsWith(a[2]))
                .map(thrown -> checked(check, thrown))
                .collect(Collectors.toList());
        Files.write(Paths.get(a[3]), lines, StandardCharsets.UTF_8);
    }

    static List<String> sitesOf(final Object rulesFile) {
        return ((List<?>) ((Map<?, ?>) rulesFile).get("rules")).stream()
                .map(rule -> String.valueOf(((Map<?, ?>) rule).get("site")))
                .collect(Collectors.toList());
    }

    static String checked(final SiteCheck check, final Map<?, ?> thrown) {
        return String.format(Locale.ROOT, "%s: %s", thrown.get("id"), check.checked(String.valueOf(thrown.get("class")),
                texts(thrown.get("frames")), texts(thrown.get("causes"))));
    }

    private static List<String> texts(final Object listed) {
        return listed instanceof List
                ? ((List<?>) listed).stream().map(String::valueOf).collect(Collectors.toList())
                : Collections.emptyList();
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it reads the file its own argument names")
    private static Object read(final String file) throws IOException {
        return JsonText.parse(new String(Files.readAllBytes(Paths.get(file)), StandardCharsets.UTF_8));
    }
}
