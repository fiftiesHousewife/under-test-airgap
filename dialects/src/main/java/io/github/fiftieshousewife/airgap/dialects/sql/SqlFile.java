package io.github.fiftieshousewife.airgap.dialects.sql;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A query whose text is fixed, kept in its own file on the class path, {@code queries/<name>.sql} beside this
 * class, read once. The file holds one statement with no semicolon: {@code ?} for each value bound to it,
 * and {@code {}} for each part {@link Sql#of} fills in. Lines starting with {@code --} say what it is for, and are
 * left out.
 */
public final class SqlFile {

    private static final String FOLDER = "queries/";
    private static final Map<String, String> QUERIES = new ConcurrentHashMap<>();

    private SqlFile() {
    }

    /**
     * @param name the file's name without {@code .sql}, such as {@code made-columns}
     * @param parts what fills each {@code {}} in it, in order
     * @return the query
     * @throws IllegalStateException if the file isn't on the class path
     */
    public static Sql of(final String name, final Sql... parts) {
        return Sql.of(text(name), parts);
    }

    /**
     * @param name the file's name without {@code .sql}
     * @return its statement as text, for a catalog query run with values bound to it
     */
    public static String text(final String name) {
        return QUERIES.computeIfAbsent(name, SqlFile::read);
    }

    private static String read(final String name) {
        try (InputStream in = SqlFile.class.getResourceAsStream(FOLDER + name + ".sql")) {
            if (in == null) {
                throw new IllegalStateException("airgap: no query " + FOLDER + name + ".sql on the class path");
            }
            return statement(new String(bytesOf(in), StandardCharsets.UTF_8));
        } catch (final IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    private static byte[] bytesOf(final InputStream in) throws IOException {
        final ByteArrayOutputStream text = new ByteArrayOutputStream();
        final byte[] buffer = new byte[4096];
        for (int read = in.read(buffer); read > 0; read = in.read(buffer)) {
            text.write(buffer, 0, read);
        }
        return text.toByteArray();
    }

    // The file's lines but its comments, joined by spaces
    static String statement(final String file) {
        return Stream.of(file.split("\n")).map(String::trim).filter(line -> !line.isEmpty() && !line.startsWith("--"))
                .collect(Collectors.joining(" "));
    }
}
