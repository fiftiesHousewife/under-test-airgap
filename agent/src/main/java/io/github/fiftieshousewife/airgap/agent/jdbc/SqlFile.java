package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.dialects.lexing.LexerRules;
import io.github.fiftieshousewife.airgap.dialects.lexing.Literals;
import io.github.fiftieshousewife.airgap.dialects.lexing.Shape;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The SQL an application sends, one JSON line for each distinct statement's shape (see {@link Literals}), with the
 * code that sent it and the library it went through; one for each kind of statement dropped, by why and who sent it,
 * with nothing of the statement; one for each error a statement was rejected with, or failed with when run; and one
 * for each column read
 * by its name from a statement's results, with the getter, and for each placeholder of a prepared statement with the
 * setter its value was bound by, never the value (see {@link SqlLines}). A statement seen before is known from its
 * text at once, with no lexing and no stack. After 20,000 shapes, one line says the limit was reached
 * and no more are written. A line that can't be written is left out.
 */
public final class SqlFile {

    static final int SHAPES = 20_000;
    private static final int TEXTS = 50_000;

    private final File file;
    private final String run;
    private final List<String> project;
    private final Map<String, String> known = new ConcurrentHashMap<>();
    private final Set<String> written = new HashSet<>();
    private final Map<String, LexerRules> rules = new HashMap<>();
    private int shapes;

    /**
     * @param file the file, beside the report
     * @param run the kind of JVM, for each line
     * @param project the project's package prefixes, to find the code that sent each statement
     */
    public SqlFile(final File file, final String run, final List<String> project) {
        this.file = file;
        this.run = run;
        this.project = new ArrayList<>(project);
    }

    /**
     * @param dialect the dialect of the connection it was sent on
     * @param sql the statement as sent
     * @param how the method it was sent by
     * @return its shape's id, or null if it was dropped
     */
    public String sent(final String dialect, final String sql, final String how) {
        final String text = dialect + '\u0000' + sql;
        final String id = known.get(text);
        if (id != null) {
            return id.isEmpty() ? null : id;
        }
        final Shape shape = Literals.shape(sql, rulesOf(dialect));
        final StackTraceElement[] frames = new Throwable().getStackTrace();
        final String[] origin = {SqlFrames.via(frames), SqlFrames.caller(project, frames)};
        if (shape.getDropped() == null) {
            write(shape.getId(), SqlLines.statement(shape, new String[] {dialect, how, run}, origin), true);
        } else {
            write(null, SqlLines.dropped(shape.getDropped(), dialect, origin), false);
        }
        remember(text, shape.getId());
        return shape.getId();
    }

    /**
     * @param id the shape's id, or null for a statement dropped
     * @param code the error the database rejected it with
     * @param line {@code rejected} as it was sent, or {@code failed} when run, having been prepared earlier
     */
    public void rejected(final String id, final int code, final String line) {
        if (id != null && code != 0) {
            write(line + " " + id + " " + code, new Json().field("line", line).field("id", id).number("code", code),
                    false);
        }
    }

    /**
     * @param id the shape of the statement whose results it was read from
     * @param column the column's name, as the application read it
     * @param getter the getter it was read by, such as {@code getString}
     */
    public void column(final String id, final String column, final String getter) {
        write(id + " " + column + " " + getter, new Json().field("line", "column").field("id", id)
                .field("column", column).field("read_as", getter), false);
    }

    /**
     * @param id the shape of the prepared statement it was bound to
     * @param position the placeholder's position, from 1
     * @param setter the setter its value was bound by, such as {@code setInt}
     */
    public void bound(final String id, final int position, final String setter) {
        write(id + " " + position + " " + setter, new Json().field("line", "bound").field("id", id)
                .number("position", position).field("set_as", setter), false);
    }

    private synchronized LexerRules rulesOf(final String dialect) {
        if (!rules.containsKey(dialect)) {
            try {
                rules.put(dialect, LexerRules.named(dialect));
            } catch (IOException unread) {
                rules.put(dialect, null);
            }
        }
        return rules.get(dialect);
    }

    private void remember(final String text, final String id) {
        if (known.size() >= TEXTS) {
            known.clear();
        }
        known.put(text, id == null ? "" : id);
    }

    // Writes the line once for its key, or for itself where it has none; a shape counts towards the limit
    private synchronized void write(final String key, final Json line, final boolean isShape) {
        final String text = line.toString();
        if (!isNew(key == null ? text : key)) {
            return;
        }
        shapes += isShape ? 1 : 0;
        append(shapes > SHAPES ? new Json().field("line", "limit").number("shapes", SHAPES).toString() : text);
    }

    private boolean isNew(final String key) {
        return shapes <= SHAPES && written.add(key);
    }

    private void append(final String line) {
        try (OutputStream out = new FileOutputStream(file, true)) {
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException unwritable) {
            // A line the agent can't write is left out; the record says only what it could write.
            unwritable.getClass();
        }
    }
}
