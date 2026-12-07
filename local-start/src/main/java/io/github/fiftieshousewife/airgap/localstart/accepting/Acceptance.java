package io.github.fiftieshousewife.airgap.localstart.accepting;

import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.Builder;

/**
 * What a finished run built, put into the project's {@code testing/} folder when it is clean, with {@code automatic}
 * set to apply. A finished loop's last start built nothing new, so what it built is stable. A file the project already
 * keeps is never written over. Each decision goes to {@link AcceptedLog#FILE}, and comes back as a console row.
 */
@Builder
public final class Acceptance {

    private static final String BEHAVIOURS = "the explorer's behaviours";
    private static final String MARK = "accepted_by: loop, clean in a run whose last start built nothing new";
    private static final Pattern FIRST_BRACE = Pattern.compile("\\{");

    private final File root;
    private final File project;
    private final File folder;
    @Builder.Default
    private final Clock clock = Clock.systemUTC();
    private final Relaunch relaunch;

    /**
     * @return a console row for each thing the run built: accepted, or why not
     * @throws IOException if a file can't be read or written
     * @throws InterruptedException if the build is stopped while the behaviours are tried
     */
    public List<String> accept() throws IOException, InterruptedException {
        final List<String> rows = new ArrayList<>();
        final Cleanliness cleanliness = new Cleanliness(folder);
        final AcceptedLog log = new AcceptedLog(new File(root, AcceptedLog.FILE), clock);
        for (final Built built : BuiltThings.in(root, Fixtures.of(root, project), folder)) {
            final String why = whyNot(built, cleanliness);
            if (why == null) {
                keep(built);
            }
            log.add(built, why);
            rows.add(row(built.getWhat() + " for " + built.getSystem(), why, built.getKept()));
        }
        if (relaunch != null && new File(folder, Explorer.BEHAVIOURS).length() > 0) {
            rows.add(acceptBehaviours(log));
        }
        return rows;
    }

    // The explorer's behaviours, kept only if a second launch answers them as the first did
    private String acceptBehaviours(final AcceptedLog log) throws IOException, InterruptedException {
        final String why = new BehavioursTrial(root, folder, relaunch).whyNot();
        final Built behaviours = new Built(BEHAVIOURS, "the application", new File(folder, Explorer.BEHAVIOURS),
                Explorer.approvedIn(root));
        log.add(behaviours, why);
        return row(BEHAVIOURS, why, behaviours.getKept());
    }

    private static String row(final String what, final String why, final File kept) {
        return (why == null ? "[+] accepted " : "[-] not accepted ") + what + (why == null ? ", into " + kept
                : ": " + why);
    }

    private static String whyNot(final Built built, final Cleanliness cleanliness) throws IOException {
        if (built.getKept().isFile()) {
            return TextFiles.read(built.getKept()).contains(TextFiles.read(built.getMade())) ? "already kept"
                    : "the project keeps another; this one is in " + built.getMade();
        }
        return cleanliness.faultOf(built);
    }

    private static void keep(final Built built) throws IOException {
        final String made = TextFiles.read(built.getMade());
        TextFiles.write(built.getKept(), BuiltThings.SCHEMA.equals(built.getWhat()) ? "-- " + MARK + "\n" + made
                : FIRST_BRACE.matcher(made).replaceFirst("{\"accepted_by\": \""
                        + MARK.substring("accepted_by: ".length()) + "\", "));
    }
}
