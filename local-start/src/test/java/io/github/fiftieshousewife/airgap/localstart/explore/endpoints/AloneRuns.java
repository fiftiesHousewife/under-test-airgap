package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.Builder;

/**
 * Each POST endpoint's run alone from a stage's starting rows, through the explorer's own {@link CreatesRun}, as a
 * drive builds it: the other POST endpoints held for their actions, the SQL record, and the exceptions each request
 * met read beside it.
 */
@Builder
public final class AloneRuns {

    private final List<Operation> posts;
    private final File record;
    private final LocalDate today;
    @Builder.Default private final List<String> start = List.of();
    private final String user;
    private final SavedCopies copies;
    private final File results;
    private final CreatesRun.Sender sender;

    /**
     * @param endpoint a POST endpoint
     * @param stage the stage whose starting rows it runs from
     * @param writers the create that wrote each table's rows in those starting rows, by table
     * @return its run alone
     */
    public EndpointRun of(final Operation endpoint, final int stage, final Map<String, String> writers) {
        return EndpointRun.builder().endpoint(endpoint).copies(copies).results(results).sender(sender)
                .record(record).runner(this::alone).stage(stage).writers(writers).build();
    }

    /** @return what makes each next stage's starting rows, running the endpoints again as each ran alone */
    public StageRows stageRows() {
        return StageRows.builder().copies(copies).runner(this::alone).sender(sender).build();
    }

    private Next alone(final Operation endpoint, final CreatesRun.Sender sending, final RunStart begun)
            throws IOException, SQLException {
        return Optional.ofNullable(run(endpoint, sending, begun.getSalt()).madeRows(written(begun, sending)).build()
                .run().get(endpoint.key())).orElseThrow(() -> new IllegalStateException(String.format(Locale.ROOT,
                        "airgap: the explorer's run of %s ended with no outcome for it", endpoint.key())));
    }

    // The writer of each table of the starting rows, each able to write another row by its own run alone, with a salt
    // of its own each time so its unique values don't clash with the rows it wrote before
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
        return CreatesRun.builder().creates(List.of(endpoint)).others(posts).record(record).today(today).salt(salt)
                .sender(sending).start(start).user(user).faults(new ServerFaults(record.getParentFile()));
    }
}
