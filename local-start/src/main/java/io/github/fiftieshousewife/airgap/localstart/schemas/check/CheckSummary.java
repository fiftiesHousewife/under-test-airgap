package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.RecordedStatement;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What a check found, as the loop says it: how many statements compile in H2; the code that sent the first few that
 * may need a dialect rule, a syntax error or a function H2 lacks, as its class, method and line, each once; and how
 * many others H2 rejected, such as for a column that isn't there, which the same SQL meets on the real database too:
 * an application's mistake, or a value it was sent built into its SQL. Why each was rejected is in the verdicts' file.
 */
public final class CheckSummary {

    private static final int REJECTED_SHOWN = 5;
    private static final Set<Integer> MAY_BE_THE_DIALECT = new HashSet<>(Arrays.asList(42_000, 42_001, 90_022));
    private static final Pattern NO_DATABASE_ACCEPTS = Pattern.compile("(?i)\\b(?:where|and|or)\\s+(?:and|or)\\b"
            + "|,\\s*from\\b|\\bwhere\\s+(?:order|group|limit)\\b|\\bwhere\\s*$"
            + "|\\bfrom\\s+\\w+(?:\\s+\\w+)?\\s+and\\b"
            + "|\\border\\s+by\\s+(?:\\?|ag[0-9a-z]{4}\\b|airgap\\b)");

    private CheckSummary() {
    }

    /**
     * @param checked what the check said, or null if it didn't run or finish
     * @param recorded the statements it checked, for the code that sent each
     * @param application the application's name, such as Ledger
     * @return the count, then each of the first rejected with its code and H2's reason, a line each
     */
    public static String of(final Checked checked, final Recorded recorded, final String application) {
        if (checked == null) {
            return "not checked in H2";
        }
        final List<String> rejected = checked.getRejected();
        final int skipped = checked.getSkipped().size();
        final StringBuilder said = new StringBuilder(String.valueOf(checked.getIds().size() - rejected.size() - skipped)
                + " of " + checked.getIds().size() + " statements compile in H2" + (skipped == 0 ? ""
                : ", " + skipped + " skipped by the stand-in's rules") + " (" + Verdicts.FILE + ")");
        mayBeTheDialect(checked, recorded, said);
        final int others = (int) rejected.stream().filter(id -> !mayBeTheDialect(checked, recorded, id)).count();
        if (others > 0) {
            said.append("\n  ").append(others).append(" more are ").append(application).append("'s: SQL no database"
                    + " accepts, or a table or column that isn't there, from a mistake in ").append(application)
                    .append(" or a value the explorer sent it");
        }
        return said.toString();
    }

    // The code that sent each statement H2 rejected for a syntax error or a missing function, each once
    private static void mayBeTheDialect(final Checked checked, final Recorded recorded, final StringBuilder said) {
        final List<String> callers = checked.getRejected().stream()
                .filter(id -> mayBeTheDialect(checked, recorded, id))
                .map(id -> shown(recorded.getStatements().get(id).getCaller())).distinct().collect(Collectors.toList());
        callers.stream().limit(REJECTED_SHOWN)
                .forEach(caller -> said.append("\n  airgap's to fix, a dialect rule may be missing: ").append(caller));
        if (callers.size() > REJECTED_SHOWN) {
            said.append("\n  and ").append(callers.size() - REJECTED_SHOWN).append(" more airgap may need to fix");
        }
    }

    // A syntax error or a missing function, in SQL some database may accept: not one with a condition left empty,
    // such as "where and", which a query builder makes when a filter is left out, nor one that sorts by a value the
    // explorer sent, such as "order by ag5aw4", which an application makes when it builds its SQL from a request
    private static boolean mayBeTheDialect(final Checked checked, final Recorded recorded, final String id) {
        final RecordedStatement statement = recorded.getStatements().get(id);
        return MAY_BE_THE_DIALECT.contains(checked.codeOf(id))
                && (statement == null || !NO_DATABASE_ACCEPTS.matcher(statement.getSql()).find());
    }

    // A caller, com.example.Ledger.find(Ledger.java:9), as its class, method and line, without its package:
    // Ledger.find:9; one written otherwise as it is
    static String shown(final String caller) {
        final int open = caller.indexOf('(');
        final int colon = caller.lastIndexOf(':');
        if (open < 0 || colon < open || !caller.endsWith(")")) {
            return caller;
        }
        final String method = caller.substring(0, open);
        final int classStart = method.lastIndexOf('.', method.lastIndexOf('.') - 1) + 1;
        return method.substring(classStart) + caller.substring(colon, caller.length() - 1);
    }
}
