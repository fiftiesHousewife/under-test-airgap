package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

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
public class HbmMappingsTest {

    public static final String HEAD = "<?xml version=\"1.0\"?>\n<!DOCTYPE hibernate-mapping PUBLIC"
            + " \"-//Hibernate/Hibernate Mapping DTD 3.0//EN\""
            + " \"http://www.hibernate.org/dtd/hibernate-mapping-3.0.dtd\">\n";
    public static final String ORDER = HEAD + "<hibernate-mapping package=\"com.example\">\n"
            + "<class name=\"Order\" table=\"ORDERS\">\n"
            + "  <id name=\"id\" type=\"long\"><column name=\"id\"/><generator class=\"native\"/></id>\n"
            + "  <property name=\"placed\" type=\"java.util.Date\" column=\"placed_at\"/>\n"
            + "  <property name=\"total\" type=\"big_decimal\"/>\n"
            + "  <property name=\"note\"/>\n"
            + "  <many-to-one name=\"customer\" class=\"com.example.Customer\"><column name=\"customer_id\"/>"
            + "</many-to-one>\n"
            + "  <set name=\"tags\" table=\"order_tags\"><key><column name=\"order_id\"/></key>"
            + "<many-to-many entity-name=\"com.example.Tag\"><column name=\"tag_id\"/></many-to-many></set>\n"
            + "  <set name=\"lines\"><key column=\"order_id\"/><one-to-many class=\"Line\"/></set>\n"
            + "</class></hibernate-mapping>";
    public static final String CUSTOMER = HEAD + "<hibernate-mapping><class name=\"com.example.Customer\">"
            + "<id name=\"id\" type=\"java.lang.String\"><generator class=\"uuid\"/></id></class>"
            + "<class name=\"com.example.Tag\" table=\"tags\"><id name=\"id\" type=\"integer\"/></class>"
            + "</hibernate-mapping>";

    private static String describe(final MappedTable table) {
        return table.getName() + " (" + table.getSource() + "): " + table.getColumns().stream()
                .map(column -> column.getName() + " " + column.getJavaType() + (column.isKey() ? " key" : "")
                        + (column.isIdentity() ? " identity" : "")).collect(Collectors.joining(", "));
    }

    @Test
    void readsEachClassItsColumnsAndItsJoinTables() {
        final List<MappedTable> tables = HbmMappings.of(Arrays.asList(new Resource("com/example/Order.hbm.xml",
                ORDER), new Resource("com/example/Customer.hbm.xml", CUSTOMER), new Resource("Broken.hbm.xml",
                "<hibernate-mapping><class"), new Resource("application.xml", ORDER.replace("ORDERS", "other"))));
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
