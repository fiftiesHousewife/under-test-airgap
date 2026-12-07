package io.github.fiftieshousewife.airgap.dialects;

import io.github.fiftieshousewife.airgap.dialects.calls.Stubs;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * One dialect's rules, for H2 standing in for that database: H2's mode and URL settings, the name the stand-in gives
 * as its database, whether its results can always be scrolled back (MySQL's driver reads them whole), a pack of
 * statements run on each new stand-in database, rewrites, and statements skipped. The
 * built-in rules are this module's {@code <name>/} resources; a project's own, in {@code testing/airgap-dialects/
 * <name>/} at the build's root, are added after them, in the same files: {@code pack.sql}, {@code rewrites.txt},
 * {@code skips.txt}. A database's schema may be added to the pack (see {@link #withSchema}), and its procedures'
 * stubs given (see {@link #withStubs}).
 */
@Getter
public final class Dialect {

    private static final int SHOWN = 80;

    private final String name;
    private final String url;
    private final String product;
    private final String version;
    private final boolean namingConstraints;
    private final String translating;
    private final boolean scrollingResults;
    private final List<String> pack = new ArrayList<>();
    private final List<Rule> rules = new ArrayList<>();
    private final List<Pattern> skips = new ArrayList<>();
    private Stubs stubs = Stubs.NONE;

    private Dialect(final String name, final Properties settings) {
        this.name = name;
        this.url = settings.getProperty("url", "jdbc:h2:mem:{db};DB_CLOSE_DELAY=-1");
        this.product = settings.getProperty("product");
        this.version = settings.getProperty("version", "0.0");
        this.namingConstraints = Boolean.parseBoolean(settings.getProperty("names_constraints", "false"));
        this.translating = settings.getProperty("translating");
        this.scrollingResults = Boolean.parseBoolean(settings.getProperty("scrolls_results", "false"));
    }

    /**
     * @param name the dialect's name, as its folder is named: {@code postgresql}
     * @param project the project's own rules for it, or null for none
     * @return its rules, built-in then the project's
     * @throws IOException if a file of rules can't be read, or the dialect isn't one this module has
     */
    public static Dialect named(final String name, final File project) throws IOException {
        if (!RuleFiles.PLAIN.matcher(name).matches()) {
            throw new IOException("not a dialect's name: " + name);
        }
        final Dialect dialect = new Dialect(name, RuleFiles.settings(name));
        dialect.add(RuleFiles.builtIn(name));
        if (project != null) {
            dialect.add(refusing(RuleFiles.inFolder(project), project));
        }
        return dialect;
    }

    /**
     * @param schema a database schema to make on each new stand-in database after the pack, such as the local-start
     *     loop infers or a person keeps in {@code testing/airgap-schemas/}: statements each ending in {@code ;} at the
     *     end of a line, {@code --} comments allowed; null, or a file that isn't there, for none
     * @return these rules, with it
     * @throws IOException if it can't be read
     */
    public Dialect withSchema(final File schema) throws IOException {
        if (schema != null && schema.isFile()) {
            for (final String statement : RuleFiles.schema(schema)) {
                refuse(Refusals.anywhere(statement), statement, schema);
            }
            pack.addAll(RuleFiles.schema(schema));
        }
        return this;
    }

    /**
     * @param file the text file of the system's procedures' stubs the local-start loop writes; null, or a file that
     *     isn't there, for none
     * @return these rules, answering calls to those procedures (see {@link Stubs})
     * @throws IOException if it can't be read
     */
    public Dialect withStubs(final File file) throws IOException {
        if (file != null && file.isFile()) {
            stubs = Stubs.read(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8), file.toString());
        }
        return this;
    }

    /**
     * @param lines the lines of the system's procedures' stubs, read from the class path
     * @param source where they were read from
     * @return these rules, answering calls to those procedures
     * @throws IOException if a line isn't one the loop writes
     */
    public Dialect withStubs(final List<String> lines, final String source) throws IOException {
        stubs = Stubs.read(lines, source);
        return this;
    }

    // A project's rules, each pack statement and each rewrite's replacement held to what no rule may hold
    private static RuleFiles refusing(final RuleFiles files, final File folder) throws IOException {
        for (final String statement : files.getPack()) {
            refuse(Refusals.inAPack(statement), statement, new File(folder, "pack.sql"));
        }
        for (final Rule rule : files.getRules()) {
            refuse(Refusals.anywhere(rule.getReplacement()), rule.toString(), new File(folder, "rewrites.txt"));
        }
        return files;
    }

    private static void refuse(final String why, final String statement, final File file) throws IOException {
        if (why != null) {
            final String shown = statement.trim();
            throw new IOException("airgap: " + file + " holds " + why + ", which no stand-in runs: "
                    + shown.substring(0, Math.min(shown.length(), SHOWN)));
        }
    }

    private void add(final RuleFiles files) {
        pack.addAll(files.getPack());
        rules.addAll(files.getRules());
        skips.addAll(files.getSkips());
    }

    /**
     * @param database the database a URL asked for
     * @return the H2 URL that stands in for it
     */
    public String urlFor(final String database) {
        return url.replace("{db}", database);
    }

    /** @return the rules applied to every statement */
    public List<Rule> always() {
        return Collections.unmodifiableList(rules.stream().filter(rule -> rule.getOnError() == 0)
                .collect(Collectors.toList()));
    }
}
