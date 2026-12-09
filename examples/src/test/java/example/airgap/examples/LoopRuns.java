package example.airgap.examples;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Runs the local-start loop on an example copied by ExampleRuns, and reads what it wrote: the schema it inferred, as
// DDL and as a Liquibase changelog, and how its replay of the approved behaviours went.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The examples and the folders this repo's build names")
final class LoopRuns {

    private static final Pattern BLANK_LINES = Pattern.compile("(?m)^\\s*\\n");
    private static final Pattern SENT_PATH = Pattern.compile("\"ended_at\":\"([^\"?]*)");
    private static final Pattern UNFILLED = Pattern.compile("[{}]|%7[BbDd]");

    private static final String CHANGELOG_ENDING = ".changelog.sql";

    private LoopRuns() {
    }

    // Runs the local-start loop, and reads the schema it inferred for the system, without the comments on its
    // evidence, which name lines of code and counts a reviewer reads but the approval needn't pin
    static String localStart(final Path build, final String system) throws IOException {
        loop(build);
        return schema(build, system + ".sql", "--");
    }

    // The same schema as a Liquibase changelog, without those comments but with Liquibase's own
    static String changelog(final Path build, final String system) throws IOException {
        return schema(build, system + CHANGELOG_ENDING, "--(?! (liquibase|changeset|rollback) )");
    }

    private static String schema(final Path build, final String name, final String comment) throws IOException {
        final Path schema = build.resolve("build/airgap/local-start/schemas/" + name);
        final String text = new String(Files.readAllBytes(schema), StandardCharsets.UTF_8);
        return BLANK_LINES.matcher(Pattern.compile("(?m)\\s*" + comment + ".*$").matcher(text).replaceAll(""))
                .replaceAll("");
    }

    // The last line of the loop's explore log: its last start's summary, or how its replay of the approved behaviours
    // went
    static String replayed(final Path build) throws IOException {
        final List<String> log = Files.readAllLines(build.resolve("build/airgap/local-start/explore.jsonl"),
                StandardCharsets.UTF_8);
        return log.get(log.size() - 1);
    }

    // Each address the explorer sent with a route's parameter still unfilled, such as /owners/{ownerId}: the log's path
    // holds the route's template, and ended_at the address sent
    static List<String> unfilledPaths(final Path build) throws IOException {
        try (Stream<String> log = Files.lines(build.resolve("build/airgap/local-start/explore.jsonl"),
                StandardCharsets.UTF_8)) {
            return log.map(SENT_PATH::matcher).filter(Matcher::find).map(found -> found.group(1))
                    .filter(path -> UNFILLED.matcher(path).find()).collect(Collectors.toList());
        }
    }

    // The routes the agent kept as the application registered them, in the loop's starts
    static String routes(final Path build) throws IOException {
        return new String(Files.readAllBytes(build.resolve("build/airgap/local-start/calls-routes.jsonl")),
                StandardCharsets.UTF_8);
    }

    // If this run approves, what the loop's last start answered becomes the example's kept behaviours
    static void approveBehaviours(final Path build, final String example) throws IOException {
        if (Boolean.getBoolean("airgap.examples.approve")) {
            Files.copy(build.resolve("build/airgap/local-start/behaviours.json"), Paths.get(
                    System.getProperty("airgap.examples"), example, "testing", "airgap-behaviours.json"),
                    StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // The example's files for another run, such as on a real database, over the copy, each system's approved changelog
    // kept as its schema, so the database is made by what a team would commit
    static Path overlaid(final Path build, final String example, final String variant) throws IOException {
        final Path approved = Paths.get(System.getProperty("airgap.examples"), example, "approved");
        ExampleRuns.copy(example + "/" + variant, build);
        final Path kept = Files.createDirectories(build.resolve("testing/airgap-schemas"));
        try (Stream<Path> files = Files.list(approved)) {
            final List<Path> changelogs = files.filter(each -> each.toString().endsWith(CHANGELOG_ENDING))
                    .collect(Collectors.toList());
            for (final Path changelog : changelogs) {
                final String name = approved.relativize(changelog).toString();
                final String system = name.substring(0, name.length() - CHANGELOG_ENDING.length());
                Files.copy(changelog, kept.resolve(system + ".sql"));
            }
        }
        return build;
    }

    static void loop(final Path build) throws IOException {
        ExampleRuns.run(build, "airgapLocalStart");
    }
}
