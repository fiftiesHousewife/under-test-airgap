package io.github.fiftieshousewife.airgap.dialects;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * One set of a dialect's rule files: pack.sql, its statements each ended by a line holding only /; rewrites.txt, one
 * Rule a line; skips.txt, one regular expression a line, a statement it finds skipped. A missing file is no rules.
 * Lines begun # are comments.
 */
@Getter(AccessLevel.PACKAGE)
public final class RuleFiles {

    static final Pattern PLAIN = Pattern.compile("[a-z0-9-]+");
    private static final String RESOURCES = "/io/github/fiftieshousewife/airgap/dialects/";
    private static final Pattern LINE_BREAK = Pattern.compile("\r?\n");
    private static final Pattern LINE_COMMENT = Pattern.compile("\\s*--.*$");
    private static final Pattern ENDING = Pattern.compile(";$");
    private static final Pattern GO = Pattern.compile("(?i)^\\s*go\\s*$");

    private final List<String> pack;
    private final List<Rule> rules = new ArrayList<>();
    private final List<Pattern> skips = new ArrayList<>();

    private RuleFiles(final String pack, final String rewrites, final String skipped) {
        this.pack = statements(pack);
        lines(rewrites).stream().map(Rule::parse).filter(Objects::nonNull).forEach(rules::add);
        lines(skipped).stream().filter(line -> !line.trim().isEmpty() && !line.startsWith("#"))
                .forEach(line -> skips.add(Pattern.compile(line.trim(), Pattern.DOTALL)));
    }

    static RuleFiles builtIn(final String dialect) throws IOException {
        return new RuleFiles(resource(dialect, "pack.sql"), resource(dialect, "rewrites.txt"),
                resource(dialect, "skips.txt"));
    }

    static RuleFiles inFolder(final File folder) throws IOException {
        return new RuleFiles(file(new File(folder, "pack.sql")), file(new File(folder, "rewrites.txt")),
                file(new File(folder, "skips.txt")));
    }

    static Properties settings(final String dialect) throws IOException {
        final String text = resource(dialect, "dialect.properties");
        if (text.isEmpty()) {
            throw new IOException("no dialect named " + dialect);
        }
        final Properties settings = new Properties();
        settings.load(new StringReader(text));
        return settings;
    }

    private static String resource(final String dialect, final String name) throws IOException {
        try (InputStream in = RuleFiles.class.getResourceAsStream(RESOURCES + dialect + "/" + name)) {
            if (in == null) {
                return "";
            }
            final ByteArrayOutputStream read = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
                read.write(buffer, 0, count);
            }
            return new String(read.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String file(final File file) throws IOException {
        return file.isFile() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "";
    }

    private static List<String> lines(final String text) {
        return text.isEmpty() ? Collections.<String>emptyList() : Arrays.asList(LINE_BREAK.split(text));
    }

    // A schema file's statements: each ends with ; at the end of a line, once its -- comment is taken off, or with a
    // line holding only go, as Sybase's and SQL Server's scripts end them; text left over, ended by neither, is refused
    static List<String> schema(final File file) throws IOException {
        final List<String> statements = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        for (final String line : lines(file(file))) {
            final String code = LINE_COMMENT.matcher(line).replaceFirst("");
            current.append(GO.matcher(code).replaceFirst("")).append('\n');
            if (ends(code)) {
                ended(current, statements);
            }
        }
        if (!current.toString().trim().isEmpty()) {
            throw new IOException(file + " ends with text no ; or go line ends, which would be lost: end each"
                    + " statement with ; or a line holding only go");
        }
        return statements;
    }

    // Whether a line ends a statement: a ; at its end, or only go
    private static boolean ends(final String code) {
        return GO.matcher(code).matches() || code.trim().endsWith(";");
    }

    private static void ended(final StringBuilder current, final List<String> statements) {
        final String statement = ENDING.matcher(current.toString().trim()).replaceFirst("");
        if (!statement.isEmpty()) {
            statements.add(statement);
        }
        current.setLength(0);
    }

    /**
     * @param text statements as a pack writes them, each ended by a line holding only /
     * @return each statement
     */
    public static List<String> statements(final String text) {
        final List<String> statements = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        for (final String line : lines(text)) {
            if ("/".equals(line.trim())) {
                statements.add(current.toString());
                current.setLength(0);
            } else if (!line.startsWith("#")) {
                current.append(line).append('\n');
            }
        }
        return statements;
    }
}
