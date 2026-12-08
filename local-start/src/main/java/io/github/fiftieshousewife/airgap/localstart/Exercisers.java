package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.explore.StartSnapshot;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.Exercise;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.starting.InTurn;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.ServedPages;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;

// What the loop runs once a start is ready: the project's own exercise, if it has one, then the explorer, with the
// application's own pages, if the settings say how to explore. The exercise goes first, so what it makes (a user, an
// order) is there for the explorer's pages to show; each writes its own log.
@Builder
final class Exercisers {

    private final LocalStartSettings settings;
    private final File root;
    private final File folder;
    private final File report;
    private final List<Resource> files;
    @Builder.Default
    private final Progress progress = Progress.NONE;
    private final boolean startOnly;

    // Both in turn; null if neither is set. In a start only, to keep each table as the application starts, neither:
    // just the data's snapshot
    Exerciser inTurn() {
        return startOnly ? new StartSnapshot(SchemaRound.recordOf(report))
                : InTurn.of(Arrays.asList(exercise(), explorer()));
    }

    private Exerciser exercise() {
        return settings.getExercise().isEmpty() ? null : Exercise.builder().command(settings.getExercise())
                .directory(root).timeLimitSeconds(settings.getTimeLimitSeconds())
                .log(new File(folder, "exercise.log")).build();
    }

    private Exerciser explorer() {
        if (settings.getExplore() == null) {
            return null;
        }
        final List<Resource> pages = new ArrayList<>();
        files.stream().filter(file -> ServedPages.reads(file.getName())).forEach(pages::add);
        return Explorer.builder().settings(settings.getExplore()).progress(progress)
                .record(SchemaRound.recordOf(report)).routes(RegisteredRoute.fileFor(report))
                .log(new File(folder, Explorer.LOG))
                .approved(Explorer.approvedIn(root)).pages(pages).project(root)
                .documents(files.stream().filter(file -> ApiDocument.wants(file.getName()))
                        .collect(Collectors.toList()))
                .build();
    }
}
