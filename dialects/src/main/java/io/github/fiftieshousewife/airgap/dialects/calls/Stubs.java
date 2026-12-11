package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * The stored procedures' stubs for one system, read from the text file the local-start loop writes from the JSON files
 * a person keeps: a line a fact, its fields separated by tabs, each URL-encoded, a null written {@code \N}. A
 * "procedure" line starts a stub; "parameter" gives a parameter's name and direction; "case" starts a case, "when" one
 * value it matches, "out" one out parameter's value, "status" its status; "rows" starts a result's columns, names and
 * types in turn, "row" one row's values; "error" an error's code and message. A procedure is found by its name in any
 * case.
 */
@SuppressFBWarnings(value = "REDOS", justification = "Matched only against a column's name and type, a few"
        + " characters from a file the project keeps")
public final class Stubs {

    public static final Stubs NONE = new Stubs();

    private static final String NULL = "\\N";
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*+");
    private static final Pattern TYPE = Pattern.compile("[A-Za-z]++(?: ?\\([0-9, ]++\\))?+");

    private final Map<String, Stub> byName = new HashMap<>();
    private final Map<String, Consumer<String[]>> kinds = new HashMap<>();
    private Stub stub;
    private StubCase stubCase;
    private Answer answer;

    private Stubs() {
        kinds.put("procedure", fields -> {
            stub = new Stub(fields[0]);
            byName.put(fields[0].toLowerCase(Locale.ROOT), stub);
        });
        kinds.put("parameter", fields -> stub.getParameters().add(fields));
        kinds.put("case", ignoredFields -> {
            stubCase = new StubCase();
            stub.getCases().add(stubCase);
        });
        kinds.put("when", fields -> stubCase.getWhen().put(fields[0].toLowerCase(Locale.ROOT), fields[1]));
        kinds.put("out", fields -> stubCase.getOut().put(fields[0].toLowerCase(Locale.ROOT), fields[1]));
        kinds.put("status", fields -> stubCase.setStatus(fields[0]));
        kinds.put("rows", fields -> addAnswer(Answer.withColumns(checked(pairs(fields)))));
        kinds.put("into", fields -> answer.setInto(fields[0].toLowerCase(Locale.ROOT)));
        kinds.put("row", fields -> answer.addRow(Arrays.asList(fields)));
        kinds.put("error", fields -> addAnswer(Answer.error(Integer.parseInt(fields[0]), fields[1])));
    }

    /**
     * @param lines the lines of a file the loop wrote
     * @param source where they were read from, for an error's message
     * @return their stubs
     * @throws IOException if a line isn't one the loop writes
     */
    public static Stubs read(final List<String> lines, final String source) throws IOException {
        final Stubs stubs = new Stubs();
        for (final String line : lines) {
            stubs.add(line, source);
        }
        return stubs;
    }

    /**
     * @param procedure a procedure's name as a call gives it
     * @return its stub; null if it has none
     */
    public Stub of(final String procedure) {
        return byName.get(procedure.toLowerCase(Locale.ROOT));
    }

    // Returns every stub, in the order the file gives them.
    Collection<Stub> all() {
        return Collections.unmodifiableCollection(byName.values());
    }

    // Returns whether there are none.
    boolean isEmpty() {
        return byName.isEmpty();
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // each way a line can be wrong is one error
    private void add(final String line, final String source) throws IOException {
        if (line.isEmpty()) {
            return;
        }
        final List<String> parts = new ArrayList<>(Arrays.asList(line.split("\t", -1)));
        final Consumer<String[]> kind = kinds.get(parts.remove(0));
        try {
            kind.accept(decoded(parts));
        } catch (RuntimeException wrong) {
            throw new IOException("not a line of procedure stubs, in " + source + ": " + line, wrong);
        }
    }

    private void addAnswer(final Answer added) {
        answer = added;
        stubCase.getAnswers().add(added);
    }

    private static List<String[]> pairs(final String[] fields) {
        final List<String[]> pairs = new ArrayList<>();
        for (int at = 0; at + 1 < fields.length; at += 2) {
            pairs.add(new String[] {fields[at], fields[at + 1]});
        }
        return Collections.unmodifiableList(pairs);
    }

    // The columns, each name a plain name and each type a type's name with its size, so no SQL can be made of them
    private static List<String[]> checked(final List<String[]> columns) {
        for (final String[] column : columns) {
            if (!NAME.matcher(column[0]).matches() || !TYPE.matcher(column[1]).matches()) {
                throw new IllegalArgumentException("not a column's name and type: " + Arrays.toString(column));
            }
        }
        return columns;
    }

    private static String[] decoded(final List<String> fields) throws IOException {
        final String[] decoded = new String[fields.size()];
        for (int at = 0; at < decoded.length; at++) {
            final String field = fields.get(at);
            decoded[at] = NULL.equals(field) ? null : decode(field);
        }
        return decoded;
    }

    private static String decode(final String field) throws UnsupportedEncodingException {
        return URLDecoder.decode(field, "UTF-8");
    }
}
