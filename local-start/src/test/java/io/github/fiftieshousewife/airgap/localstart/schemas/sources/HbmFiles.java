package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

// Hibernate mapping files for the tests that read them: an order with its join table, and a customer and a tag
public final class HbmFiles {

    private static final String HEAD = "<?xml version=\"1.0\"?>\n<!DOCTYPE hibernate-mapping PUBLIC"
            + " \"-//Hibernate/Hibernate Mapping DTD 3.0//EN\""
            + " \"http://www.hibernate.org/dtd/hibernate-mapping-3.0.dtd\">\n";
    private static final String ORDER = HEAD + "<hibernate-mapping package=\"com.example\">\n"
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
    private static final String CUSTOMER = HEAD + "<hibernate-mapping><class name=\"com.example.Customer\">"
            + "<id name=\"id\" type=\"java.lang.String\"><generator class=\"uuid\"/></id></class>"
            + "<class name=\"com.example.Tag\" table=\"tags\"><id name=\"id\" type=\"integer\"/></class>"
            + "</hibernate-mapping>";

    private HbmFiles() {
    }

    public static String orderMapping() {
        return ORDER;
    }

    public static String customerMapping() {
        return CUSTOMER;
    }
}
