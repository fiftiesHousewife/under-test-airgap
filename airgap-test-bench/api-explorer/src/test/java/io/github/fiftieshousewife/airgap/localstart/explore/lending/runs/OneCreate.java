package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** How one create ended in a run on the small lending API, and the requests the API served during the run. */
public final class OneCreate {

    private final Next.Step step;
    private final String path;
    private final List<String> served;

    private OneCreate(final Next.Step step, final String route, final List<String> served) {
        this.step = step;
        this.path = route.substring(route.indexOf(' ') + 1);
        this.served = served;
    }

    /**
     * @param folder where the run's records are written
     * @param route the create's method and path: {@code POST /api/receipts}
     * @return how the create ended, among the run of every create
     * @throws IOException if the API or the records can't be reached
     * @throws SQLException if the database can't be read
     * @throws InterruptedException if the run is stopped
     */
    public static OneCreate run(final Path folder, final String route)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        final Next ended = CreatesOnLending.run(lending, folder).get(route);
        return new OneCreate(ended == null ? null : ended.getStep(), route, lending.served());
    }

    /** @return how the create's last try ended */
    public Next.Step getStep() {
        return step;
    }

    /** @return the number of requests the API served on the create's path, up to its first 2xx */
    public long getTries() {
        return untilMade(served, path).size();
    }

    /**
     * @param served each request the API served, as its status, path and body
     * @param path a create's path, such as {@code /api/receipts}
     * @return the requests on the path up to its first 2xx: its tries, not the body with only its required fields
     *     sent once it was made
     */
    public static List<String> untilMade(final List<String> served, final String path) {
        final List<String> tries = new ArrayList<>();
        for (final String line : served) {
            if (line.contains(" " + path + " ") && (tries.isEmpty() || !tries.get(tries.size() - 1).startsWith("2"))) {
                tries.add(line);
            }
        }
        return tries;
    }

    /** @return each request the API served, as its status, path and body */
    public List<String> getServed() {
        return Collections.unmodifiableList(served);
    }

    @Override
    public String toString() {
        return String.join("\n", served);
    }
}
