package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.record.ReadValue;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader.Recorded;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The table a try made its row in, by the key its INSERT generated where the response returns that key, as an
// application responds to a create with the new row's id. For a body of rows' ids, examples and dates, whose INSERT
// binds too few of the values sent to tell its table. An INSERT that is the application's record of the request is
// passed over: its key may be the same small number
final class ReturnedKey {

    private final Set<String> returned;
    private final Collection<String> sent;

    private ReturnedKey(final Set<String> returned, final Collection<String> sent) {
        this.returned = returned;
        this.sent = sent;
    }

    static Optional<String> of(final List<Recorded> recorded, final String response, final Collection<String> sent) {
        final ReturnedKey key = new ReturnedKey(ids(response), sent);
        final Map<String, Ran> last = new HashMap<>();
        for (final Recorded each : recorded) {
            if (each instanceof Ran) {
                last.put(each.getThread() + each.getSql(), (Ran) each);
                continue;
            }
            final Optional<String> table = key.tableOf(last.get(each.getThread() + each.getSql()), (Got) each);
            if (table.isPresent()) {
                return table;
            }
        }
        return Optional.empty();
    }

    private Optional<String> tableOf(final Ran ran, final Got got) {
        if (!isKeyOfTheRow(ran, got)) {
            return Optional.empty();
        }
        final ReadStatement read = StatementReader.read(ran.getSql());
        return MadeIn.isInsert(read) && isReturned(got) ? Optional.of(LookupConditions.plain(read.getTables().get(0)))
                : Optional.empty();
    }

    private boolean isKeyOfTheRow(final Ran ran, final Got got) {
        return ran != null && got.isGeneratedKeys() && !MadeIn.isRecordOfTheRequest(ran, sent);
    }

    private boolean isReturned(final Got got) {
        return got.getValues().stream().map(ReadValue::getText).anyMatch(returned::contains);
    }

    // The whole numbers at the top of a response that is a JSON object, as text
    static Set<String> ids(final String response) {
        final Object parsed = parsed(response);
        return parsed instanceof Map ? ((Map<?, ?>) parsed).values().stream().filter(Double.class::isInstance)
                .map(number -> BigDecimal.valueOf((Double) number).stripTrailingZeros())
                .filter(number -> number.scale() <= 0).map(BigDecimal::toPlainString).collect(Collectors.toSet())
                : Collections.emptySet();
    }

    private static Object parsed(final String response) {
        try {
            return response == null ? null : JsonText.parse(response.trim());
        } catch (final IllegalArgumentException notJson) {
            return null;
        }
    }
}
