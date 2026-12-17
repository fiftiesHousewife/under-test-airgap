package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import lombok.Builder;

/**
 * Each POST endpoint's isolated run from a stage's starting rows, through the explorer's own {@link CreatesRun}, as a
 * drive builds it: the other POST endpoints held for their actions, the SQL record, and the exceptions each request
 * met read beside it.
 */
@Builder
public final class IsolatedRuns {

    private final List<Operation> posts;
    private final File record;
    private final LocalDate today;
    @Builder.Default private final List<String> start = Collections.emptyList();
    private final String user;
    private final SavedCopies copies;
    private final File results;
    private final CreatesRun.Sender sender;
    private final BiConsumer<String, Next> ended;
    @Builder.Default private final AtomicInteger runs = new AtomicInteger();
    private final AtomicReference<NotedRecord> sharedRecord = new AtomicReference<>();

    /**
     * @param endpoint a POST endpoint
     * @param stage the stage whose starting rows it runs from
     * @param writers the create that wrote each table's rows in those starting rows, by table
     * @return its isolated run
     */
    public EndpointRun of(final Operation endpoint, final int stage, final Map<String, String> writers) {
        return EndpointRun.builder().endpoint(endpoint).copies(copies).results(results).sender(sender)
                .record(record).noted(noted()).runner(this::isolated).stage(stage).writers(writers).build();
    }

    /** @return what makes each next stage's starting rows, from the rows each success kept */
    public StageRows stageRows() {
        return StageRows.builder().copies(copies).build();
    }

    private NotedRecord noted() {
        sharedRecord.compareAndSet(null, new NotedRecord(record));
        return sharedRecord.get();
    }

    private Next isolated(final Operation endpoint, final CreatesRun.Sender sending, final RunStart begun)
            throws IOException, SQLException {
        final Next next = Optional.ofNullable(run(endpoint, sending, begun.getSalt()).madeRows(written(begun, sending))
                .build().run().get(endpoint.key())).orElseThrow(() -> new IllegalStateException(String.format(
                        Locale.ROOT, "airgap: the explorer's run of %s ended with no outcome for it", endpoint.key())));
        if (ended != null) {
            ended.accept(endpoint.key(), next);
        }
        return next;
    }

    // The writer of each table of the starting rows, each able to write another row by its own isolated run, with a
    // salt of its own each time so its unique values don't clash with the rows it wrote before
    private MadeRows written(final RunStart begun, final CreatesRun.Sender sending) {
        final MadeRows written = new MadeRows();
        final AtomicInteger times = new AtomicInteger();
        begun.getWriters().forEach((table, route) -> posts.stream().filter(post -> post.key().equals(route))
                .findFirst().ifPresent(writer -> written.made(table, route, () -> again(writer, sending, String.format(
                        Locale.ROOT, "%s-again-%d", begun.getSalt(), times.incrementAndGet())))));
        return written;
    }

    private int again(final Operation writer, final CreatesRun.Sender sending, final String salt) {
        try {
            return run(writer, sending, salt).build().run().get(writer.key()).isMade() ? 200 : 0;
        } catch (IOException | SQLException unmade) {
            throw new IllegalStateException(unmade);
        }
    }

    private CreatesRun.CreatesRunBuilder run(final Operation endpoint, final CreatesRun.Sender sending,
            final String salt) throws IOException {
        return CreatesRun.builder().creates(Collections.singletonList(endpoint)).others(posts).record(record)
                .today(today).salt(salt).sender(sending).start(start).user(user)
                .faults(new ServerFaults(record.getParentFile(),
                        String.format(Locale.ROOT, "run%d", runs.incrementAndGet())));
    }
}
