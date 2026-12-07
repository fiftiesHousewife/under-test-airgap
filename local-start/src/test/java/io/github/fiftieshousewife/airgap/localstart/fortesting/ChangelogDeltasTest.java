package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The changelog fixture keeps every changeset as written and appends what the loop finds since, a column in a table
// already written as a changeset that adds it, and the rows it made up as seed rows, a changeset for each table.
class ChangelogDeltasTest {

    private static final String HEADER = "-- liquibase formatted sql\n-- airgap-schema: dialect=postgresql\n";
    private static final String ORDERS = "\n-- changeset airgap:orders\nCREATE TABLE orders (\n"
            + "    id BIGINT, -- id = ?\n    total DECIMAL(19,2) -- total > ?\n);\n-- rollback DROP TABLE orders;\n";
    private static final String ROWS = "\n-- changeset airgap:made-up-rows context:airgap-made-up-rows\n"
            + "INSERT INTO orders (id) VALUES (1);\n";
    private static final String SEED_ORDERS = "\n-- changeset airgap:seed-orders context:airgap-seed\n"
            + "-- airgap: the rows the explorer met\nINSERT INTO orders (id) VALUES (1);\n"
            + "-- rollback DELETE FROM orders;\n";

    @Test
    void writesTheMadeUpRowsAsSeedRowsThenAppendsOnlyThoseOfATableFoundSince() {
        final String fixture = ChangelogDeltas.appended("", HEADER + ORDERS + ROWS);
        final String later = ROWS + "INSERT INTO customers (id) VALUES (1);\n";
        assertAll(
                () -> assertThat(fixture).isEqualTo(HEADER + ORDERS + SEED_ORDERS),
                () -> assertThat(ChangelogDeltas.appended(fixture, HEADER + ORDERS + later))
                        .isEqualTo(fixture + SEED_ORDERS.replace("orders", "customers")));
    }

    @Test
    void keepsWhatIsWrittenAndAppendsAColumnAndATableFoundSince() {
        final String fixture = ChangelogDeltas.appended("", HEADER + ORDERS);
        final String fresh = HEADER + "\n-- changeset airgap:orders\nCREATE TABLE orders (\n    id BIGINT,"
                + " -- id = ?\n    placed DATE, -- placed < ?\n    total DECIMAL(19,2) -- total > ?\n);\n"
                + "\n-- changeset airgap:customers\nCREATE TABLE customers (\n    id BIGINT -- id = ?\n);\n";
        final String updated = ChangelogDeltas.appended(fixture, fresh);
        assertAll(
                () -> assertThat(updated).startsWith(fixture),
                () -> assertThat(updated.substring(fixture.length())).isEqualTo(
                        "\n-- changeset airgap:orders/placed\n-- airgap: a column found since the table was written\n"
                        + "ALTER TABLE orders ADD COLUMN placed DATE; -- placed < ?\n"
                        + "-- rollback ALTER TABLE orders DROP COLUMN placed;\n"
                        + "\n-- changeset airgap:customers\nCREATE TABLE customers (\n    id BIGINT -- id = ?\n);\n"),
                () -> assertThat(ChangelogDeltas.appended(updated, fresh)).isEqualTo(updated));
    }
}
