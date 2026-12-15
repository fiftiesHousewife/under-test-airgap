package io.github.fiftieshousewife.airgap.testbench.fortesting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.behaviourtests.BehaviourTests;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.standins.mail.KeptMail;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Writes what the test bench generates for the examples' approved behaviours, as one application's, into the folder
 * named, so the build compiles it and holds it to this repo's own checks: the component written for testing and its
 * tests.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folders the build passes it, never a user's")
public final class GeneratedSamples {

    private GeneratedSamples() {
    }

    /**
     * @param args the folder to write into, then the repo's root
     * @throws IOException if a file can't be read or written
     */
    public static void main(final String[] args) throws IOException {
        final Path into = Paths.get(args[0]);
        final Path root = Paths.get(args[1]);
        final Path behaviours = into.resolve("airgap-behaviours.json");
        Files.createDirectories(into);
        combined(behaviours, root.resolve("example-applications/petclinic/testing/airgap-behaviours.json"),
                root.resolve("example-applications/oracle-hr/testing/airgap-behaviours.json"));
        mailedLogin(into);
        write(into, "org.example.sample.SampleApplication", behaviours);
    }

    // A login by a mailed code beside the behaviours, so the filter that replays it is compiled and checked too
    private static void mailedLogin(final Path into) throws IOException {
        final Map<String, Object> asked = Map.of("method", "POST", "address", "/api/twofactor?deliveryMethod=email",
                "content_type", "", "body", "");
        final Map<String, Object> validated = Map.of("method", "POST", "address",
                "/api/twofactor/validate?token={code}", "content_type", "", "body", "");
        new ObjectMapper().writeValue(into.resolve(RecordedLogin.FILE).toFile(), Map.of("asked", asked, "validated",
                validated, "code_length", 6, "headers", List.of("X-Token"), "token", "token", "tokens_given",
                List.of("3f9a0c77b2e14d6a9c01")));
    }

    // One application's behaviours from both examples', as a project has one component: two would be copies of each
    // other, which the copy-paste check rightly refuses
    private static void combined(final Path into, final Path... examples) throws IOException {
        final ObjectMapper json = new ObjectMapper();
        final ArrayNode all = json.createArrayNode();
        for (final Path example : examples) {
            json.readTree(example.toFile()).withArray("behaviours").forEach(all::add);
        }
        json.writeValue(into.toFile(), json.createObjectNode().set("behaviours", all));
    }

    private static void write(final Path into, final String main, final Path behaviours) throws IOException {
        final Map<String, String> sources = new LinkedHashMap<>(BehaviourTests.launching(behaviours.toFile(), main,
                "testing/airgap-test-bench.json"));
        ForTestingSource.files(main, Arrays.asList("--server.port=0", "--spring.profiles.active=airgap"),
                List.of(ChangelogsSource.PREFIX + "db", KeptMail.SETTING + "mail"))
                .forEach((path, text) -> sources.put(BehaviourTests.JAVA + path, text));
        for (final Map.Entry<String, String> source : sources.entrySet()) {
            final Path file = into.resolve(source.getKey());
            Files.createDirectories(Objects.requireNonNull(file.getParent(), "the source's folder"));
            Files.write(file, source.getValue().getBytes(StandardCharsets.UTF_8));
        }
    }
}
