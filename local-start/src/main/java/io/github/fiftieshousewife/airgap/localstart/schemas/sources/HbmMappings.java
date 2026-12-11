package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * The tables Hibernate's mapping files ({@code *.hbm.xml}) name, read without running Hibernate: each class's table,
 * its id, properties and many-to-one columns, and the join tables of its many-to-many collections (see {@link
 * HbmClass}). Each file is parsed with no DTD or entity fetched, since a mapping file names Hibernate's DTD by its URL;
 * one that doesn't parse is passed over.
 */
public final class HbmMappings {

    private HbmMappings() {
    }

    /**
     * @param name a file's path on the class path
     * @return whether it is a Hibernate mapping file
     */
    public static boolean wants(final String name) {
        return name.endsWith(".hbm.xml");
    }

    /**
     * @param resources the files read, of which the mapping files are used
     * @return the tables they map, class by class, each class's join tables after its own
     */
    public static List<MappedTable> of(final List<Resource> resources) {
        final Map<Element, String> classes = new LinkedHashMap<>();
        resources.stream()
                .filter(resource -> wants(resource.getName()))
                .forEach(resource -> classesIn(resource).forEach(each -> classes.put(each, resource.getName())));
        final Map<String, String> ids = new HashMap<>();
        classes.keySet().forEach(each -> ids.put(HbmClass.simple(each.getAttribute("name")), HbmClass.idType(each)));
        final List<MappedTable> tables = new ArrayList<>();
        classes.forEach((each, source) -> tables.addAll(new HbmClass(each, source, ids).tables()));
        return tables;
    }

    @SuppressFBWarnings(value = "XXE_DOCUMENT", justification = "parser() fetches no DTD and expands no external"
            + " entity")
    private static List<Element> classesIn(final Resource resource) {
        final List<Element> classes = new ArrayList<>();
        try {
            final NodeList found = parser().parse(new InputSource(new StringReader(resource.getText())))
                    .getElementsByTagName("class");
            for (int at = 0; at < found.getLength(); at++) {
                classes.add((Element) found.item(at));
            }
        } catch (SAXException | IOException | ParserConfigurationException unreadable) {
            return classes;
        }
        return classes;
    }

    // A parser that fetches nothing: no DTD, no external entity
    private static DocumentBuilder parser() throws ParserConfigurationException {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        final DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setEntityResolver((ignoredPublicId, ignoredSystemId) -> new InputSource(new StringReader("")));
        return builder;
    }
}
