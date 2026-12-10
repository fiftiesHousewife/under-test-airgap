package io.github.fiftieshousewife.airgap.dialects.data.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

// A catalog query runs once for each database by name, until the rows kept are forgotten, as after a statement that
// changes a schema
class KnownCatalogTest {

    // A database that names itself
    private static Database named(final String name) {
        return new Database() {
            @Override
            public List<String[]> rows(final Sql sql, final int columns, final String... parameters) {
                return Collections.singletonList(new String[] {name});
            }

            @Override
            public void run(final Sql sql) {
                // the cache runs no statement
            }
        };
    }

    private static List<String[]> keyOf(final Database database, final AtomicInteger asked) throws Exception {
        return KnownCatalog.rows(database, "primary key of PUBLIC.ORDERS", () -> {
            asked.incrementAndGet();
            return Collections.singletonList(new String[] {"ID"});
        });
    }

    @Test
    void runsAQueryOnceForEachDatabaseUntilForgotten() throws Exception {
        KnownCatalog.forgotten();
        final AtomicInteger shop = new AtomicInteger();
        final AtomicInteger ledger = new AtomicInteger();
        keyOf(named("SHOP"), shop);
        keyOf(named("SHOP"), shop);
        keyOf(named("LEDGER"), ledger);
        final int shopBefore = shop.get();
        KnownCatalog.forgotten();
        keyOf(named("SHOP"), shop);
        assertAll(
                () -> assertThat(shopBefore).isEqualTo(1),
                () -> assertThat(ledger).hasValue(1),
                () -> assertThat(shop).hasValue(2));
    }
}
