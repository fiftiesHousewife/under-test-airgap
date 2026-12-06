package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import java.util.List;

/** What a check found, as the loop says it: how many statements compile in H2, and the first few that don't. */
public final class CheckSummary {

    private static final int REJECTED_SHOWN = 5;

    private CheckSummary() {
    }

    /**
     * @param checked what the check said, or null if it didn't run or finish
     * @param recorded the statements it checked, for the code that sent each
     * @return the count, then each of the first rejected with its code and H2's reason, a line each
     */
    public static String of(final Checked checked, final Recorded recorded) {
        if (checked == null) {
            return "; not checked in H2";
        }
        final List<String> rejected = checked.getRejected();
        final int skipped = checked.getSkipped().size();
        final StringBuilder said = new StringBuilder("; " + (checked.getIds().size() - rejected.size() - skipped)
                + " of " + checked.getIds().size() + " statements compile in H2" + (skipped == 0 ? ""
                : ", " + skipped + " skipped by the stand-in's rules") + " (" + Verdicts.FILE + ")");
        rejected.stream().limit(REJECTED_SHOWN).forEach(id -> said.append("\n    rejected: ")
                .append(recorded.getStatements().get(id).getCaller()).append(": ").append(checked.messageOf(id)));
        return said.toString();
    }
}
