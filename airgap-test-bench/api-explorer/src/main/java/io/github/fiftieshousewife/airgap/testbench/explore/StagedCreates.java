package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.ParentRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.IsolatedRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.EndpointRun;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.StagedEndpoints;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.Builder;

// The creates run first in order on one database, as the runner in order runs them (see CreatesByDepth), so the login
// and the rows they make are in place; then each at the top level that failed, in isolation from a stage's starting
// rows, the databases put back to them first (see StagedEndpoints), so its end doesn't depend on which ran before it.
// Stage 0 is the databases as the first pass left them; each endpoint's tries and outcome are kept under endpoints/ in
// the loop's folder, each stage's copy in stages/. The databases are then put back to the last stage's copy, which
// holds every success's rows, and the creates under an id that failed run again in order from it, their parents' rows
// found there
@Builder
final class StagedCreates implements AutoCloseable {

    private final File record;
    private final List<Operation> posts;
    private final LocalDate today;
    private final List<String> start;
    private final Supplier<String> user;
    private final CreatesRun.Sender sender;
    private final Progress progress;
    private final ParentRows parents;
    private final CreatesByDepth.Runner inOrder;
    private final BiConsumer<String, Next> each;
    private final AtomicInteger isolatedRuns = new AtomicInteger();
    private SavedCopies copies;

    Map<String, Next> run(final List<Operation> creates) throws IOException {
        final Map<String, Next> ended = new LinkedHashMap<>(CreatesByDepth.run(creates, parents, inOrder));
        final List<Operation> failed = creates.stream().filter(create -> isTopLevel(create)
                && !succeeded(ended.get(create.key()))).collect(Collectors.toList());
        if (!failed.isEmpty()) {
            try {
                saved().save(EndpointRun.STAGE_0);
                copies.putBack(EndpointRun.stageName(staged(failed, ended)));
            } catch (SQLException unreached) {
                throw new IOException(unreached);
            }
            parents.keep(ended);
            ended.putAll(CreatesByDepth.run(creates.stream().filter(create -> create.key().contains("{")
                    && !succeeded(ended.get(create.key()))).collect(Collectors.toList()), parents, inOrder));
        }
        return ended;
    }

    private static boolean isTopLevel(final Operation create) {
        return CreatesByDepth.isCreate(create) && !create.key().contains("{");
    }

    private static boolean succeeded(final Next next) {
        return next != null && next.getStep() == Next.Step.SUCCEEDED;
    }

    // Runs the creates in isolation through the stages; the last stage, whose starting rows hold every success's rows
    private int staged(final List<Operation> top, final Map<String, Next> ended)
            throws IOException, SQLException {
        final IsolatedRuns runs = IsolatedRuns.builder().posts(posts).record(record).today(today).start(start)
                .user(user.get()).copies(saved()).results(folder()).sender(sender)
                .nextRun(isolatedRuns::incrementAndGet)
                .ended((create, next) -> {
                    if (!succeeded(ended.get(create))) {
                        ended.put(create, next);
                    }
                    each.accept(create, next);
                }).build();
        final StagedEndpoints stages = StagedEndpoints.builder().endpoints(top).runs(runs::of)
                .rows(runs.stageRows())
                .reporter((name, text) -> progress.row(String.format(Locale.ROOT, "%s: %s", name, text))).build();
        stages.run();
        return stages.lastStage();
    }

    private SavedCopies saved() throws IOException, SQLException {
        if (copies == null) {
            copies = SavedCopies.of(StandInDatabases.beside(record), new File(folder(), "stages"));
        }
        return copies;
    }

    private File folder() {
        return record.getAbsoluteFile().getParentFile();
    }

    @Override
    public void close() throws IOException {
        try {
            if (copies != null) {
                copies.close();
            }
        } catch (SQLException unclosed) {
            throw new IOException(unclosed);
        }
    }
}
