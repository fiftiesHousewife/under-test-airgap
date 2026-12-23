package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Charge;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ChargeRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Client;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ClientRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Loan;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.LoanRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Office;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.OfficeRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Product;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ProductRepository;
import java.math.BigDecimal;
import java.util.Map;
import java.util.function.Function;

// Each table's repository, served over the lending API's tables (see TableRepositories), each row read back from its
// columns, which the record names table.column
final class LendingRepositories {

    final OfficeRepository offices;
    final ClientRepository clients;
    final ProductRepository products;
    final LoanRepository loans;
    final ChargeRepository charges;
    private final LendingTables tables;
    private final LendingRecord record;

    LendingRepositories(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
        this.offices = served("m_office", row -> new Office(id(row, "m_office"), text(row, "m_office.name")))
                .as(OfficeRepository.class);
        this.clients = served("m_client", row -> new Client(id(row, "m_client"), id(row, "m_client.office"),
                text(row, "m_client.name"))).as(ClientRepository.class);
        this.products = served("m_product_loan", row -> new Product(id(row, "m_product_loan"),
                text(row, "m_product_loan.name"), text(row, "m_product_loan.short_name")))
                .as(ProductRepository.class);
        this.loans = served("m_loan", row -> new Loan(id(row, "m_loan"), id(row, "m_loan.client"),
                id(row, "m_loan.product"))).as(LoanRepository.class);
        this.charges = served("m_loan_charge", row -> new Charge(id(row, "m_loan_charge"),
                id(row, "m_loan_charge.loan"), (BigDecimal) row.get("m_loan_charge.amount")))
                .as(ChargeRepository.class);
    }

    private TableRepositories served(final String table, final Function<Map<String, Object>, Object> rows) {
        return TableRepositories.builder().table(table).tables(tables).record(record).rows(rows).build();
    }

    // A key column's value: the row's id, or the id the row's column of the name given with _id holds
    private static long id(final Map<String, Object> row, final String column) {
        return ((Number) row.get(column.contains(".") ? column + "_id" : column + ".id")).longValue();
    }

    private static String text(final Map<String, Object> row, final String column) {
        return String.valueOf(row.get(column));
    }
}
