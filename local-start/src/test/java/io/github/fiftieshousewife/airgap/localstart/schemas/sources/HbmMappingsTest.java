package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import static io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmFiles.customerMapping;
import static io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmFiles.orderMapping;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// Hibernate's mapping files are read without running Hibernate, and without fetching the DTD they name: each class's
// table, its id (an identity where generated natively), its properties typed by Hibernate's names or Java's, its
// many-to-one columns typed as the other class's id, and its many-to-many join tables; a file that doesn't parse is
// passed over.
class HbmMappingsTest {

    static String describe(final MappedTable table) {
        return table.getName() + " (" + table.getSource() + "): " + table.getColumns().stream()
                .map(column -> column.getName() + " " + column.getJavaType() + (column.isKey() ? " key" : "")
                        + (column.isIdentity() ? " identity" : "")).collect(Collectors.joining(", "));
    }

    @Test
    void readsEachClassItsColumnsAndItsJoinTables() {
        final List<MappedTable> tables = HbmMappings.of(Arrays.asList(
                new Resource("com/example/Order.hbm.xml", orderMapping()),
                new Resource("com/example/Customer.hbm.xml", customerMapping()),
                new Resource("Broken.hbm.xml", "<hibernate-mapping><class"),
                new Resource("application.xml", orderMapping().replace("ORDERS", "other"))));
        assertThat(tables.stream().map(HbmMappingsTest::describe)).containsExactly(
                "orders (com/example/Order.hbm.xml): id Long key identity, placed_at java.util.Date,"
                        + " total BigDecimal, note null, customer_id java.lang.String",
                "order_tags (com/example/Order.hbm.xml): order_id Long, tag_id Integer",
                "customer (com/example/Customer.hbm.xml): id java.lang.String key",
                "tags (com/example/Customer.hbm.xml): id Integer key");
    }

    @Test
    void wantsOnlyMappingFiles() {
        assertAll(
                () -> assertThat(HbmMappings.wants("com/example/Order.hbm.xml")).isTrue(),
                () -> assertThat(HbmMappings.wants("applicationContext.xml")).isFalse());
    }
}
