package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A route's handler names its tests' group and operation, unless it is a framework's own, such as the actuator's.
class SubjectsTest {

    @TempDir
    Path folder;

    private Behaviour about(final Subjects subjects, final URL root, final String path) throws IOException {
        final Route route = Route.mapped("GET", URI.create(root + path.substring(1)).toURL());
        return subjects.about(Behaviour.sent(route, Collections.emptyMap(), ValueTokens.given(Collections.emptyMap())),
                route);
    }

    @Test
    void namesByTheApplicationsHandlerButNotByAFrameworks() throws IOException {
        final File routes = folder.resolve("routes.jsonl").toFile();
        Files.write(routes.toPath(), Arrays.asList(
                "{\"method\": \"GET\", \"path\": \"/owners/find\","
                        + " \"handler\": \"com.example.owner.OwnerController.initFindForm\"}",
                "{\"method\": \"GET\", \"path\": \"/actuator/health\", \"handler\": \"org.springframework"
                        + ".boot.actuate.endpoint.web.servlet.AbstractWebMvcEndpointHandlerMapping$OperationHandler"
                        + ".handle\"}"),
                StandardCharsets.UTF_8);
        final URL root = URI.create("http://localhost:8080/").toURL();
        final Subjects subjects = Subjects.of(routes, root);
        final Behaviour owner = about(subjects, root, "/owners/find");
        final Behaviour health = about(subjects, root, "/actuator/health");
        assertAll(
                () -> assertThat(owner.getGroup()).isEqualTo("OwnerController"),
                () -> assertThat(owner.getOperation()).isEqualTo("initFindForm"),
                () -> assertThat(health.getGroup()).isEmpty(),
                () -> assertThat(health.getOperation()).isEmpty());
    }
}
