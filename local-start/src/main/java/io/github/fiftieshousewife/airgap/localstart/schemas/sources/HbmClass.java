package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

// One <class> of a Hibernate mapping file: its table (named, or the class's simple name), its id, a key the database
// gives values to where its generator is native, identity or increment; each property, version and timestamp, with its
// type; each many-to-one, typed as the id of the class it names; and each collection with a table of its own, a join
// table of its key and the other class's id. A column is named by its <column>, its column attribute, or its name.
final class HbmClass {

    private static final Set<String> IDENTITIES = new HashSet<>(Arrays.asList("native", "identity", "increment"));
    private static final Set<String> PROPERTIES = new HashSet<>(Arrays.asList("property", "version", "timestamp"));
    private static final Set<String> COLLECTIONS = new HashSet<>(Arrays.asList("set", "bag", "list", "idbag", "map"));
    private static final Map<String, String> TYPES = new HashMap<>();

    static {
        Arrays.stream(("string:String integer:Integer int:Integer long:Long short:Short byte:Byte"
                + " double:Double float:Float big_decimal:BigDecimal big_integer:BigInteger boolean:Boolean"
                + " yes_no:Boolean true_false:Boolean date:java.sql.Date time:Time timestamp:Timestamp"
                + " calendar:Timestamp text:String character:Character binary:[B").split(" "))
                .forEach(pair -> TYPES.put(pair.substring(0, pair.indexOf(':')),
                        pair.substring(pair.indexOf(':') + 1)));
    }

    private final Element element;
    private final String source;
    private final Map<String, String> ids;

    HbmClass(final Element element, final String source, final Map<String, String> ids) {
        this.element = element;
        this.source = source;
        this.ids = ids;
    }

    // The class's simple name, from a name given in full or not
    static String simple(final String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }

    // The Java type of the class's id, or null if it names none
    static String idType(final Element element) {
        final Element id = first(element, "id");
        return id == null ? null : typeOf(id);
    }

    List<MappedTable> tables() {
        final List<MappedColumn> columns = new ArrayList<>();
        final List<MappedTable> tables = new ArrayList<>();
        for (final Element child : children(element)) {
            final MappedColumn column = columnOf(child);
            if (column != null) {
                columns.add(column);
            } else if (COLLECTIONS.contains(child.getTagName()) && !child.getAttribute("table").isEmpty()) {
                tables.add(joinTable(child));
            }
        }
        tables.add(0, new MappedTable(tableName(), source, columns));
        return tables;
    }

    private String tableName() {
        final String table = element.getAttribute("table");
        return lower(table.isEmpty() ? simple(element.getAttribute("name")) : table);
    }

    // The column an <id>, property or <many-to-one> maps, or null for another element
    private MappedColumn columnOf(final Element child) {
        final String tag = child.getTagName();
        if ("id".equals(tag)) {
            final Element generator = first(child, "generator");
            return MappedColumn.builder().name(columnName(child)).javaType(typeOf(child)).key(true)
                    .identity(generator != null && IDENTITIES.contains(generator.getAttribute("class"))).build();
        }
        if (PROPERTIES.contains(tag)) {
            return MappedColumn.builder().name(columnName(child)).javaType(typeOf(child)).build();
        }
        return "many-to-one".equals(tag) ? MappedColumn.builder().name(columnName(child)).javaType(idOf(child))
                .build() : null;
    }

    private MappedTable joinTable(final Element collection) {
        final List<MappedColumn> columns = new ArrayList<>();
        final Element key = first(collection, "key");
        final Element other = first(collection, "many-to-many");
        if (key != null) {
            columns.add(MappedColumn.builder().name(columnName(key)).javaType(idType(element)).build());
        }
        if (other != null) {
            columns.add(MappedColumn.builder().name(columnName(other)).javaType(idOf(other)).build());
        }
        return new MappedTable(lower(collection.getAttribute("table")), source, columns);
    }

    // The Java type of the id of the class an element names, by its class or entity-name
    private String idOf(final Element reference) {
        final String byClass = reference.getAttribute("class");
        final String named = byClass.isEmpty() ? reference.getAttribute("entity-name") : byClass;
        return ids.get(simple(named));
    }

    private static String columnName(final Element mapped) {
        final Element column = first(mapped, "column");
        if (column != null) {
            return lower(column.getAttribute("name"));
        }
        final String byColumn = mapped.getAttribute("column");
        return lower(byColumn.isEmpty() ? mapped.getAttribute("name") : byColumn);
    }

    // The Java class an element's type names: Hibernate's own names (string, big_decimal) as their classes; a
    // timestamp element is a timestamp unless typed; null if untyped
    private static String typeOf(final Element mapped) {
        final String type = mapped.getAttribute("type");
        if (type.isEmpty()) {
            return "timestamp".equals(mapped.getTagName()) ? "Timestamp" : null;
        }
        return TYPES.getOrDefault(type, type);
    }

    private static Element first(final Element parent, final String tag) {
        return children(parent).stream().filter(child -> tag.equals(child.getTagName())).findFirst().orElse(null);
    }

    private static List<Element> children(final Element parent) {
        final List<Element> elements = new ArrayList<>();
        final NodeList nodes = parent.getChildNodes();
        for (int at = 0; at < nodes.getLength(); at++) {
            if (nodes.item(at).getNodeType() == Node.ELEMENT_NODE) {
                elements.add((Element) nodes.item(at));
            }
        }
        return elements;
    }

    private static String lower(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
