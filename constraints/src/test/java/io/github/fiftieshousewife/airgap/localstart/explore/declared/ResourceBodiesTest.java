package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.ClassNode;

// The class a JAX-RS resource method reads its body into, found beside the class a document's schema was made from;
// its dates Jackson reads only as ISO writes them, with no @JsonFormat; and its fields nothing beside it reads
class ResourceBodiesTest {

    private static final String SEARCH = "io/github/fiftieshousewife/airgap/localstart/explore/declared/fixture/search";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static ClassPathFiles files() throws URISyntaxException {
        return new ClassPathFiles(Collections.singletonList(new File(ResourceBodiesTest.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI())));
    }

    @Test
    void findsTheClassTheMethodServingThePathReadsItsBodyInto() throws URISyntaxException {
        final ClassPathFiles files = files();
        final ResourceBodies bodies = new ResourceBodies(files, new ClassFiles(files));
        assertAll(
                () -> assertThat(bodies.of(SEARCH, "POST", "/app/api/v1/search/advance").map(node -> node.name))
                        .contains(SEARCH + "/AdHocSearch"),
                () -> assertThat(bodies.of(SEARCH, "POST", "/app/api/v1/search/%7Bentity%7D/saved")).isEmpty(),
                () -> assertThat(bodies.of(SEARCH, "GET", "/app/api/v1/search")).isEmpty(),
                () -> assertThat(bodies.of(SEARCH, "POST", "/app/api/v1/other/advance")).isEmpty());
    }

    @Test
    void keepsTheFieldsTheBodysClassHoldsThatNothingBesideItReads() throws URISyntaxException {
        final ClassPathFiles files = files();
        final ClassFiles classes = new ClassFiles(files);
        final ClassNode body = classes.named(SEARCH + "/AdHocSearch").orElseThrow();
        assertThat(new UnreadFields(files, classes).of(body, Arrays.asList("entities", "channel", "offices")))
                .containsExactly("entities");
    }

    @Test
    void readsADateWithNoPatternOfItsOwnAsAnIsoDate() throws URISyntaxException {
        final List<String> fields = Arrays.asList("entities", "loanFromDate", "loanToDate");
        final Map<String, Declared> declared = new BodyConstraints(files()).of("AdHocSearch", fields);
        assertThat(declared).containsOnly(entry("loanFromDate", new Declared(false,
                Collections.singletonMap("format", "date"), Collections.emptyList())));
    }

    @Test
    void typesEachFieldByTheFormatItsJavaTypeGivesIt() throws URISyntaxException {
        final Map<String, Declared> declared = new BodyConstraints(files()).of("PaymentOrder", Arrays.asList("payee",
                "currency", "language", "reference", "signature", "priority", "cutOff"));
        assertThat(declared).containsOnly(format("currency", "currency"), format("language", "locale"),
                format("reference", "uuid"), format("signature", "byte"), format("priority", "char"),
                format("cutOff", "time"));
    }

    private static Map.Entry<String, Declared> format(final String field, final String format) {
        return entry(field, new Declared(false, Collections.singletonMap("format", format), Collections.emptyList()));
    }
}
