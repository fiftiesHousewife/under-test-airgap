package io.github.fiftieshousewife.airgap.localstart.h2check;

import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.CheckSummary;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Checked;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.MigrationTools;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * After an attempt, judges the SQL recorded for each database H2 stands in for whose schema the loop doesn't infer:
 * by what the run itself found, since the application sent each statement to the stand-in with its real values,
 * against the schema it really had, kept or made by its own migrations. A statement H2 rejected when it was sent is
 * rejected, with H2's error; every other compiled, one that failed only when run, for a value, among them. Each verdict
 * goes into {@link Verdicts#FILE}, and a line says how many statements compiled in H2.
 */
@Builder
public final class OwnSchemaChecks {

    static final String REJECTED = "rejected by H2 when the application sent it";
    private static final Pattern FIRST_SEPARATOR = Pattern.compile("; ");

    private final String h2;
    private final Verdicts verdicts;
    private final SchemaFiles files;
    private final File record;
    @Builder.Default
    private final String application = "the application";

    /**
     * @param systems the loop's systems
     * @return a line for each judged, saying how many of its statements compiled
     * @throws IOException if the record can't be read or the verdicts written
     */
    public List<String> run(final List<ExternalSystem> systems) throws IOException {
        final List<String> said = new ArrayList<>();
        for (final ExternalSystem system : record.isFile() ? systems : Collections.<ExternalSystem>emptyList()) {
            said.addAll(isJudged(system) ? judge(system) : Collections.<String>emptyList());
        }
        return said;
    }

    private boolean isJudged(final ExternalSystem system) {
        return DialectStandIns.APPROACH.equals(system.getApproach()) && !files.infers(system);
    }

    // How the system's statements went, as a line, or none if nothing was recorded in its dialect
    private List<String> judge(final ExternalSystem system) throws IOException {
        final Recorded recorded = Recorded.read(Collections.singletonList(record.toPath()), Dialects.of(system));
        if (recorded.getStatements().isEmpty()) {
            return Collections.emptyList();
        }
        final List<String> lines = new ArrayList<>(Collections.singletonList(h2));
        recorded.getStatements().keySet().forEach(id -> lines.add(String.join("\t", id, verdictOf(recorded, id))));
        final File kept = files.of(system);
        final Checked checked = new Checked(kept == null ? record : kept, lines);
        verdicts.add(system.getId(), checked, recorded);
        final String schema = kept == null ? "" : ", against " + kept.getName();
        return Collections.singletonList(FIRST_SEPARATOR.matcher(String.format(Locale.ROOT, "%s%s%s", system.getId(),
                schema, CheckSummary.of(checked, recorded, application))).replaceFirst(": "));
    }

    // Compiled, unless H2 rejected it when sent, and it wasn't a migration tool asking for its own table, which the
    // real database rejects too until the tool makes it
    private static String verdictOf(final Recorded recorded, final String id) {
        final Integer code = recorded.codeRejectedWhenSent(id);
        return code == null || MigrationTools.isLookingForItsOwnTable(recorded.getStatements().get(id).getSql(), code)
                ? "0\t" : String.join("\t", String.valueOf(code), REJECTED);
    }
}
