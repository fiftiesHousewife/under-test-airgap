package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

// Loan originators: each needs a name and an external id no other has, though the document marks only the name
// required, and may name a channel and a type, each by the id of a code value. No route makes code values, so their
// lookups find no row, and an originator is made only without them
final class Originators {

    private final LendingRecord record;
    private long lastKey;

    Originators(final LendingRecord record) {
        this.record = record;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Response> missing = Arrays.asList("name", "externalId").stream()
                .filter(field -> body.get(field) == null || String.valueOf(body.get(field)).isEmpty()).findFirst()
                .map(Response::mandatory);
        if (missing.isPresent()) {
            return missing.get();
        }
        record.query("SELECT id FROM m_loan_originator WHERE external_id = ?",
                Collections.singletonList(body.get("externalId")), new ArrayList<>());
        final Optional<Long> code = codeValue(body);
        if (code.isPresent()) {
            record.query("SELECT id FROM m_code_value WHERE id = ?", Collections.singletonList(code.get()),
                    new ArrayList<>());
            return Response.missing("Code value", code.get());
        }
        final long id = ++lastKey;
        record.insert("INSERT INTO m_loan_originator (name, external_id) VALUES (?, ?)",
                Arrays.asList(body.get("name"), body.get("externalId")), id);
        return Response.ok(id);
    }

    private static Optional<Long> codeValue(final Map<?, ?> body) {
        return Arrays.asList("channelTypeId", "originatorTypeId").stream()
                .map(field -> BodyValues.wholeNumber(body, field)).filter(Optional::isPresent).map(Optional::get)
                .findFirst();
    }
}
