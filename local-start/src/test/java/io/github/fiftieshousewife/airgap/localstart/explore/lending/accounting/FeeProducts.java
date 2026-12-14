package io.github.fiftieshousewife.airgap.localstart.explore.lending.accounting;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

// Fee products, each with an accounting rule: NONE, or ACCRUAL, under which its income account must be a GL account
// of the income type. The account is checked after the rule is read, so a product with an account of another type
// fails with a 403 that names the field and the type expected, as an application that maps accounts to products does.
// The database holds one GL account, an asset's, and the API makes none, so only NONE can be made
public final class FeeProducts {

    private static final String RULE = "accountingRule";
    private static final String INCOME = "incomeAccountId";
    private static final int INCOME_TYPE = 4;
    private static final String ACCOUNT = "SELECT * FROM acc_gl_account WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_fee_product (name, accounting_rule) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    FeeProducts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new FeeProducts(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        try {
            return checked(body);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response checked(final Map<?, ?> body) throws IOException, SQLException {
        final Optional<Response> wrong = Stream.of("name", RULE).filter(field -> body.get(field) == null).findFirst()
                .map(Response::mandatory).or(() -> ruleWrong(body.get(RULE)));
        final Optional<Response> unmapped = wrong.isPresent() || !"ACCRUAL".equals(body.get(RULE)) ? wrong
                : accountWrong(body);
        return unmapped.isPresent() ? unmapped.get()
                : saved(String.valueOf(body.get("name")), String.valueOf(body.get(RULE)));
    }

    private static Optional<Response> ruleWrong(final Object rule) {
        return List.of("NONE", "ACCRUAL").contains(rule) ? Optional.empty()
                : Optional.of(Response.unsupportedValue(RULE, String.valueOf(rule)));
    }

    private Optional<Response> accountWrong(final Map<?, ?> body) throws IOException, SQLException {
        if (body.get(INCOME) == null) {
            return Optional.of(Response.mandatory(INCOME));
        }
        final Optional<Long> number = BodyValues.wholeNumber(body, INCOME);
        if (number.isEmpty()) {
            return Optional.of(Response.notANumber(INCOME, String.valueOf(body.get(INCOME))));
        }
        final long account = number.get();
        final List<Map<String, Object>> rows = tables.query(ACCOUNT, "acc_gl_account", account);
        record.query(ACCOUNT, Collections.singletonList(account), rows);
        if (rows.isEmpty()) {
            return Optional.of(Response.missing("GL account", account));
        }
        final Object type = rows.get(0).get("acc_gl_account.classification_enum");
        return ((Number) type).intValue() == INCOME_TYPE ? Optional.empty() : Optional.of(Response.ruleBroken(
                String.format(Locale.ROOT, "GL account %s for %s is of type %s, expected one among [%d]", account,
                        INCOME, type, INCOME_TYPE)));
    }

    private Response saved(final String name, final String rule) throws IOException, SQLException {
        final long id = tables.insert("m_fee_product", Map.of("name", name, "accounting_rule", rule));
        record.insert(INSERT, List.of(name, rule), id);
        return Response.ok(id);
    }
}
