package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After a start with nothing refused, ready or not, the loop tries each round in turn: the first that builds something
// new has it start again, and says what was built; once none does, a ready start finishes it.
class LocalStartRoundsTest {

    private static final StartResult READY = new StartResult(true, null, Collections.<String>emptyList());

    // Builds one thing, then nothing new; says what it was asked about
    private static Round once(final String what, final List<String> asked) {
        return new Round() {
            private boolean built;

            @Override
            public List<String> build(final StartResult result) {
                asked.add(what);
                final List<String> lines = built ? Collections.<String>emptyList() : Collections.singletonList(what);
                built = true;
                return lines;
            }

            @Override
            public String saying() {
                return "built " + what + " for:";
            }
        };
    }

    @Test
    void startsAgainWhileARoundBuildsSomethingNew(@TempDir final Path folder) throws IOException,
            InterruptedException {
        final List<String> asked = new ArrayList<>();
        final List<StartResult> ends = new ArrayList<>(Arrays.asList(READY, READY, READY));
        final Outcome outcome = LocalStart.builder().standIns(new StandIns(LocalStartSettings.parse("{}",
                folder.toFile()))).starter(() -> ends.remove(0)).report(folder.resolve("calls.jsonl").toFile())
                .profile(folder.resolve("application-local.properties").toFile()).maxStarts(5)
                .rounds(Arrays.asList(once("a schema", asked), once("answers", asked))).build().run();
        assertAll(
                () -> assertThat(outcome.isFinished()).isTrue(),
                () -> assertThat(outcome.getStarts()).containsExactly("start 1: ready, 0 new refused",
                        "built a schema for:\n  a schema", "start 2: ready, 0 new refused",
                        "built answers for:\n  answers", "start 3: ready, 0 new refused"),
                () -> assertThat(asked).containsExactly("a schema", "a schema", "answers", "a schema", "answers"));
    }

    @Test
    void tellsTheConsoleEachStartAndWhatItsRoundsBuilt(@TempDir final Path folder) throws IOException,
            InterruptedException {
        final List<String> told = new ArrayList<>();
        final List<StartResult> ends = new ArrayList<>(Arrays.asList(READY, READY));
        LocalStart.builder().standIns(new StandIns(LocalStartSettings.parse("{}", folder.toFile())))
                .starter(() -> ends.remove(0)).report(folder.resolve("calls.jsonl").toFile())
                .profile(folder.resolve("application-local.properties").toFile()).maxStarts(5)
                .rounds(Arrays.asList(once("a schema", new ArrayList<>()))).progress(new Told(told)).build().run();
        assertThat(told).containsExactly("began 1", "[ok] ready, 0 new refused", "[+] built a schema for:\n  a schema",
                "began 2", "[ok] ready, 0 new refused");
    }

    // What the loop tells the console, a line each
    private static final class Told implements Progress {

        private final List<String> lines;

        Told(final List<String> lines) {
            this.lines = lines;
        }

        @Override
        public void began(final int start) {
            lines.add("began " + start);
        }

        @Override
        public void row(final String text) {
            lines.add(text);
        }
    }
}
