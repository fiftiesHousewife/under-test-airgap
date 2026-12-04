package io.github.fiftieshousewife.airgap.localstart.accepting;

import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;

// The explorer's behaviours are put where they are approved, and the application launched once more to replay them:
// they stay only if every one answers as it did, which shows they don't depend on what changes from launch to launch.
final class BehavioursTrial {

    private final File root;
    private final File folder;
    private final Relaunch relaunch;

    BehavioursTrial(final File root, final File folder, final Relaunch relaunch) {
        this.root = root;
        this.folder = folder;
        this.relaunch = relaunch;
    }

    // Why they weren't kept; null when they were
    String whyNot() throws IOException, InterruptedException {
        final File made = new File(folder, Explorer.BEHAVIOURS);
        final File kept = Explorer.approvedIn(root);
        if (kept.isFile() || !made.isFile() || made.length() == 0) {
            return kept.isFile() ? "the project keeps its own" : "the explorer kept none";
        }
        TextFiles.write(kept, TextFiles.read(made));
        relaunch.run();
        final String differed = differedIn(new File(folder, Explorer.LOG));
        if (differed != null) {
            Files.delete(kept.toPath());
        }
        return differed;
    }

    // From the replay's summary, the log's last line: null if every behaviour answered as approved
    private static String differedIn(final File log) throws IOException {
        final String[] lines = TextFiles.readOr(log, "").trim().split("\n");
        final Map<?, ?> replay = Values.map(Values.object(JsonText.parse(lines[lines.length - 1].isEmpty() ? "{}"
                : lines[lines.length - 1]), Explorer.LOG), "replay");
        final int replayed = Values.number(replay, "replayed", 0);
        final int same = Values.number(replay, "as_approved", 0);
        return replayed > 0 && same == replayed ? null
                : (replayed - same) + " of " + replayed + " answered otherwise on a second launch";
    }
}
