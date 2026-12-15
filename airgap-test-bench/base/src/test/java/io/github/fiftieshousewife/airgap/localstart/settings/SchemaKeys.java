package io.github.fiftieshousewife.airgap.localstart.settings;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** The local-start settings' schema and guide, as the tests of each settings reader's keys read them. */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Only the repo's own schema and guide, named here")
public final class SchemaKeys {

    private SchemaKeys() {
    }

    /**
     * @param path the names leading to an object in the schema, such as properties, explore
     * @return the names of that object's properties, sorted
     * @throws IOException if the schema can't be read
     */
    public static Set<String> at(final String... path) throws IOException {
        Object node = JsonText.parse(read("../../schema/airgap-local-start.schema.json"));
        for (final String name : path) {
            node = ((Map<?, ?>) node).get(name);
        }
        return ((Map<?, ?>) ((Map<?, ?>) node).get("properties")).keySet().stream().map(String::valueOf)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * @param keys a reader's keys
     * @return those the local-start guide doesn't name in backticks
     * @throws IOException if the guide can't be read
     */
    public static List<String> notInTheGuide(final List<String> keys) throws IOException {
        final String guide = read("../../docs/guides/local-start.md");
        final List<String> missing = new ArrayList<>();
        keys.stream().filter(key -> !key.startsWith("$") && !guide.contains("`" + key + "`")).forEach(missing::add);
        return missing;
    }

    /**
     * @param keys a reader's keys
     * @return them sorted, without $schema, which names the schema and is no setting
     */
    public static Set<String> sorted(final List<String> keys) {
        return keys.stream().filter(key -> !key.startsWith("$")).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String read(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }
}
