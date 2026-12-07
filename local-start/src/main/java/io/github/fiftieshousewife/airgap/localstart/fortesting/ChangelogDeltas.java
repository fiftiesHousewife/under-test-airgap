package io.github.fiftieshousewife.airgap.localstart.fortesting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A system's changelog fixture, kept with the tests, brought up to date with what the loop has since inferred: every
// changeset already written is kept as written, since Liquibase refuses one that changed once it has run; a schema,
// sequence or table found since is appended as its own changeset; a column found since in a table already written
// is appended as a changeset that adds it; and the rows the loop made up are appended as seed rows (see SeedRows).
final class ChangelogDeltas {

    private static final String CHANGESET = "-- changeset ";
    private static final String MADE_UP_ROWS = "airgap:made-up-rows";
    private static final Pattern TABLE = Pattern.compile("(?m)^CREATE TABLE (\\S+) \\($");
    private static final Pattern COLUMN = Pattern.compile("(?m)^    (?!PRIMARY KEY )(\\S+) (.*?),?( -- .*)?$");
    private static final Pattern TRAILING_SPACE = Pattern.compile("\\s+$");
    private static final Pattern ADDED = Pattern.compile("(?m)^ALTER TABLE \\S+ ADD COLUMN (\\S+) ");

    private ChangelogDeltas() {
    }

    // existing: the fixture as it is, or empty if there is none yet; fresh: the changelog the loop wrote from its
    // latest inference. The fixture with what is new appended, or the fresh changelog if there was none; either way
    // with its made-up rows as seed rows
    static String appended(final String existing, final String fresh) {
        final Map<String, String> freshSets = changesets(fresh);
        final String madeUp = freshSets.remove(MADE_UP_ROWS);
        if (madeUp != null) {
            freshSets.putAll(SeedRows.of(madeUp));
        }
        if (existing.trim().isEmpty()) {
            return headerOf(fresh) + String.join("", freshSets.values());
        }
        final Map<String, String> written = changesets(existing);
        final StringBuilder fixture = new StringBuilder(existing.endsWith("\n") ? existing : existing + "\n");
        freshSets.forEach((id, changeset) -> fixture.append(written.containsKey(id) ? addedColumns(id, changeset,
                written) : changeset));
        return fixture.toString();
    }

    // The columns of a table changeset not yet in the fixture's table of that id, each as a changeset that adds it
    private static String addedColumns(final String id, final String changeset, final Map<String, String> written) {
        final Matcher table = TABLE.matcher(changeset);
        if (!table.find()) {
            return "";
        }
        final List<String> known = columnsOf(id, written);
        final StringBuilder added = new StringBuilder();
        final Matcher column = COLUMN.matcher(changeset.substring(table.end()));
        while (column.find()) {
            final String name = column.group(1);
            if (!known.contains(name)) {
                added.append(addColumn(id, table.group(1), column));
            }
        }
        return added.toString();
    }

    private static String addColumn(final String id, final String table, final Matcher column) {
        final String name = column.group(1);
        return "\n" + CHANGESET + id + "/" + name + "\n-- airgap: a column found since the table was written\n"
                + "ALTER TABLE " + table + " ADD COLUMN " + name + " " + column.group(2) + ";"
                + (column.group(3) == null ? "" : column.group(3)) + "\n-- rollback ALTER TABLE " + table
                + " DROP COLUMN " + name + ";\n";
    }

    // The columns the fixture has for a table: those its changeset created, then those added to it since
    private static List<String> columnsOf(final String id, final Map<String, String> written) {
        final List<String> names = new ArrayList<>();
        final String created = written.get(id);
        final Matcher table = TABLE.matcher(created);
        final Matcher column = COLUMN.matcher(table.find() ? created.substring(table.end()) : "");
        while (column.find()) {
            names.add(column.group(1));
        }
        written.forEach((other, changeset) -> {
            final Matcher added = ADDED.matcher(changeset);
            if (other.startsWith(id + "/") && added.find()) {
                names.add(added.group(1));
            }
        });
        return names;
    }

    // Each changeset by its id, airgap:orders, with its text from its changeset line to the next one's
    private static Map<String, String> changesets(final String changelog) {
        final Map<String, String> sets = new LinkedHashMap<>();
        int at = changelog.indexOf(CHANGESET);
        while (at >= 0) {
            final int next = changelog.indexOf("\n" + CHANGESET, at);
            final int end = next < 0 ? changelog.length() : next + 1;
            final String changeset = changelog.substring(at, end);
            final String line = changeset.substring(CHANGESET.length(), changeset.indexOf('\n'));
            sets.put(line.split(" ", 2)[0], "\n" + changeset.trim() + "\n");
            at = next < 0 ? -1 : next + 1;
        }
        return sets;
    }

    private static String headerOf(final String changelog) {
        final int first = changelog.indexOf(CHANGESET);
        return first < 0 ? changelog : TRAILING_SPACE.matcher(changelog.substring(0, first)).replaceFirst("") + "\n";
    }
}
