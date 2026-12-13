package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Sends a command on a row, with an id as each try is sent, and passes over the lines the SQL record gained while it
 * ran, so the next try reads only its own.
 */
public final class SentCommands implements BiFunction<RowCommand, String, Integer> {

    private final Sending sender;
    private final ServerFaults faults;
    private final GrowingFile record;

    /** Sends a request to the application. */
    public interface Sending {

        /**
         * @param route the operation's route
         * @param values the values sent, by name
         * @param request the request, with its id among its headers
         * @return its status and response
         * @throws IOException if it couldn't be sent
         */
        TrySent send(String route, Map<String, String> values, Sent request) throws IOException;
    }

    /**
     * @param sender sends each command
     * @param faults the server's faults, for each request's id
     * @param record the SQL record
     */
    public SentCommands(final Sending sender, final ServerFaults faults, final GrowingFile record) {
        this.sender = sender;
        this.faults = faults;
        this.record = record;
    }

    /** Passes over the lines the SQL record gained, as a request sent outside the tries made them. */
    public void passOver() {
        try {
            record.gained();
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }

    @Override
    public Integer apply(final RowCommand command, final String key) {
        try {
            final Map<String, String> values = command.values(key);
            final Sent request = command.getOperation().sent(values);
            final Map<String, String> headers = new LinkedHashMap<>(request.getHeaders());
            headers.put(ServerFaults.ID_HEADER, faults.nextId());
            final int status = sender.send(command.getOperation().key(), values,
                    request.toBuilder().headers(headers).build()).getStatus();
            record.gained();
            return status;
        } catch (IOException unsent) {
            throw new UncheckedIOException(unsent);
        }
    }
}
