package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.FaultCodeValues;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.RowCommand;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import lombok.Builder;

// The values a command's field takes, learned from the code the application runs for one it doesn't know: the command
// sent once to a row with a value no code compares with, and the texts the method its exception was thrown in
// compares the field with (see FaultCodeValues); none if it met no exception
@Builder
final class CommandValues implements BiFunction<RowCommand, String, List<String>> {

    private final BiFunction<RowCommand, String, Integer> send;
    private final ServerFaults faults;
    private final FaultCodeValues values;

    @Override
    public List<String> apply(final RowCommand unknown, final String key) {
        if (send.apply(unknown, key) / 100 == 2) {
            return Collections.emptyList();
        }
        try {
            return faults.lastThrown().map(fault -> values.apply(fault, Collections.singleton(unknown.getField()))
                    .getOrDefault(unknown.getField(), Collections.emptyList())).orElse(Collections.emptyList());
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }
}
