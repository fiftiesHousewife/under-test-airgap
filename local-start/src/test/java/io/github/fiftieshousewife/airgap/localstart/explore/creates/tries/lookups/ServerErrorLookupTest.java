package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A server error just after a lookup of a field's marker found no row, as code that uses a row it read without
// checking it fails: the field is sent the code of a row that exists, whether or not its marker was cut first to fit
// a short column
class ServerErrorLookupTest {

    private static final String CURRENCY = "amount.currency";
    private static final int CODE_LENGTH = 3;

    @Test
    void sendsTheFieldARowsValueAfterAServerErrorThatFollowedItsLookup() {
        final CreateTries tries = tries();

        final Map<String, String> body = tries.after(crashed(tries.body().get(CURRENCY))).getBody();

        assertThat(body).containsEntry(CURRENCY, "USD");
    }

    @Test
    void sendsTheFieldARowsValueWhenItsMarkerWasCutToFitTheColumnFirst() {
        final CreateTries tries = tries();
        final String marker = tries.body().get(CURRENCY);
        tries.after(TryOutcome.builder().status(400).text("The parameter note is not supported.")
                .tooLong(Map.of(marker, CODE_LENGTH)).build());

        final Map<String, String> body = tries.after(crashed(tries.body().get(CURRENCY))).getBody();

        assertThat(body).containsEntry(CURRENCY, "USD");
    }

    @Test
    void sendsTheFieldARowsValueAfterTheAccountTheTryNamedWasMadeForIt() {
        final CreateTries tries = tries();
        final String account = tries.body().get("accountId");
        tries.after(TryOutcome.builder().status(404).text("Savings account with external identifier " + account
                + " does not exist").lookups(List.of(lookup("m_savings_account", "external_id", account))).build());
        tries.rowMade("123");

        final Map<String, String> body = tries.after(crashed(tries.body().get(CURRENCY))).getBody();

        assertThat(body).containsEntry(CURRENCY, "USD");
    }

    private static CreateTries tries() {
        final Map<String, Field> fields = new LinkedHashMap<>();
        Arrays.asList(field("accountId", "string", null), field("amount.amount", "number", "60"),
                field(CURRENCY, "string", null)).forEach(each -> fields.put(each.getName(), each));
        return new CreateTries(fields, lookup -> "m_currency".equals(lookup.getTable()) ? Optional.of("USD")
                : Optional.empty(), new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 14), "test")
                .of("POST /requests", fields.values()));
    }

    private static TryOutcome crashed(final String currency) {
        return TryOutcome.builder().status(500).text("{\"status\":500,\"error\":\"Internal Server Error\"}")
                .lookups(List.of(lookup("m_currency", "code", currency))).build();
    }

    private static Lookup lookup(final String table, final String column, final String value) {
        return Lookup.builder().table(table).column(column).value(value)
                .conditions(RowConditions.builder().table(table).lookedUpBy(column).build()).build();
    }
}
