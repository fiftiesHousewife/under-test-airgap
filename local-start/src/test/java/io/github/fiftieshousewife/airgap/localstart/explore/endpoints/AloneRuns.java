package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import lombok.Builder;

/**
 * Each POST endpoint's run alone from stage 0's starting rows, through the explorer's own {@link CreatesRun}, as a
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

    /** @param endpoint a POST endpoint @return its run alone */
    public EndpointRun of(final Operation endpoint) {
        return EndpointRun.builder().endpoint(endpoint).copies(copies).results(results).sender(sender)
                .record(record).runner(this::alone).build();
    }

    private Next alone(final Operation endpoint, final CreatesRun.Sender sending, final String salt)
            throws IOException, SQLException {
        return CreatesRun.builder().creates(List.of(endpoint)).others(posts).record(record).today(today).salt(salt)
                .sender(sending).start(start).user(user).faults(new ServerFaults(record.getParentFile())).build()
                .run().get(endpoint.key());
    }
}
