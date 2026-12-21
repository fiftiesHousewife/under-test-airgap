package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Limits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.PathsStamp;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules.RowRules;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules.RuleReading;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules.RulesFile;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Writes one handler's paths, read outside the application, for the solve inside it to read, stamped with
 * {@link PathsStamp} so a solve blocks them once the classes or path reading change; and beside them its rules file,
 * one rule for each error site (see {@link RuleReading}) and for each of the database's rules on a row it saves (see
 * {@link RowRules}), for people and the solve to read. Path reading goes as far as the limits the system property
 * {@link #LIMITS_PROPERTY} holds, as {@link Limits#of(String)} reads them.
 */
public final class WritePathsProgram {

    public static final String LIMITS_PROPERTY = "airgap.pathReadingLimits";
    private static final String PATHS = ".paths";
    private static final int REPORT = 5;

    private WritePathsProgram() {
    }

    /**
     * @param a the class folders' file, whose jars are the libraries the application runs with, the handler's owner,
     *     name and descriptor, the file to write and, where the agent ran the application, its report, beside which are
     *     the stand-in's H2 servers, for the database's rules, and the methods each request entered, for the methods
     *     the handler's requests were seen to run
     * @throws Exception if a file can't be read or written
     */
    @SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
            justification = "A program run by hand: it reads and writes the files its own arguments name; any failure"
                    + " ends it")
    public static void main(final String... a) throws Exception {
        final String folders = new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8);
        final CompletableFuture<String> stamp = CompletableFuture.supplyAsync(() -> stampOf(folders));
        final Walker walker = walkerOf(folders);
        final AgentReport report = a.length > REPORT ? new AgentReport(Paths.get(a[REPORT])) : null;
        walker.entered(report == null ? Collections.emptySet() : report.enteredWith(new MethodRef(a[1], a[2], a[3])));
        final List<PathTo> paths = new ArrayList<>(walker.paths(a[1], a[2], a[3]));
        try (ObjectOutputStream out = new SharingOutput(new BufferedOutputStream(
                Files.newOutputStream(Paths.get(a[4]))))) {
            out.writeUTF(stamp.get());
            out.writeObject(paths);
        }
        final RowRules rows = new RowRules(walker);
        final Catalog catalog = report == null ? null
                : CatalogOfStandIn.read(report.servers().toString(), rows.tables(paths));
        final List<Rule> rules = new ArrayList<>(new RuleReading(walker).of(paths));
        rules.addAll(rows.of(paths, catalog));
        RulesFile.write(rulesFile(a[4]), Terms.simple(a[1]) + "." + a[2], new RulesFile.Found(rules,
                catalog == null ? Collections.emptyList() : rows.disagreements(paths, catalog), walker.bounds()));
    }

    private static Walker walkerOf(final String folders) throws IOException {
        final Walker walker = Walker.ofFolderList(folders, librariesIn(folders));
        walker.limitedBy(Limits.of(System.getProperty(LIMITS_PROPERTY, "")));
        return walker;
    }

    // The jars among the folders listed: the libraries the application runs with, read where it doesn't hold a class
    static Libraries librariesIn(final String folders) {
        return new Libraries(new ClassPathFiles(Arrays.stream(folders.trim().split("\\s+"))
                .filter(f -> f.endsWith(".jar"))
                .map(File::new)
                .collect(Collectors.toList())));
    }

    // The rules file beside the paths file: loans.paths gives loans.rules.json
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it writes beside the file its own argument names")
    static Path rulesFile(final String pathsFile) {
        final String base = pathsFile.endsWith(PATHS)
                ? pathsFile.substring(0, pathsFile.length() - PATHS.length())
                : pathsFile;
        return Paths.get(base + ".rules.json");
    }

    // The stamp, worked out on another thread while the paths are read, from the class files as they were at first
    private static String stampOf(final String folders) {
        try {
            return PathsStamp.ofFolderList(folders);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
