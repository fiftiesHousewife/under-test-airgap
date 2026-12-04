package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A form with named buttons is a route for each, but one that only leaves the form, since an old application's page
// often acts only on the button it was sent. Found by the Openfire trial, whose create pages check for their create
// button and otherwise show the form again, so the explorer never made a group or a user, and each page showing one
// failed. A button is left out by its name's words, so a cancel is, but not a sendFeedback, which holds back; an image
// button is sent as a browser sends it, as the point clicked. A word to avoid keeps the explorer from pressing a button
// it names, as Openfire's test of its SMS settings, which connected to a gateway on this machine.
class FormFieldsTest {

    private static final String PAGE = "<form action=\"group-create.jsp\" method=\"post\"><input name=\"name\">"
            + "<input type=\"hidden\" name=\"csrf\" value=\"t0k3n\"><input type=\"submit\" name=\"create\""
            + " value=\"Create\"><button name=\"another\">Create another</button><input type=\"submit\""
            + " name=\"cancel\" value=\"Cancel\"><input type=\"submit\" name=\"sendFeedback\" value=\"Send\"></form>"
            + "<form action=\"search.jsp\"><input name=\"q\"><input type=\"image\" name=\"go\" src=\"go.png\"></form>";

    @Test
    void makesARouteForEachNamedButtonButOneThatLeaves() throws MalformedURLException {
        final Map<String, Route> routes = PageReader.routes(new Page(URI.create("http://localhost:9090/a.jsp")
                .toURL(), 200, PAGE)).stream()
                .collect(Collectors.toMap(Route::key, Function.identity(), (one, other) -> one));
        assertAll(
                () -> assertThat(routes.keySet()).contains("POST /group-create.jsp [create]",
                        "POST /group-create.jsp [another]", "POST /group-create.jsp [sendFeedback]")
                        .noneMatch(key -> key.contains("cancel")).doesNotContain("POST /group-create.jsp"),
                () -> assertThat(routes.get("POST /group-create.jsp [create]").getPressed())
                        .containsEntry("create", "Create").hasSize(1),
                () -> assertThat(routes.get("GET /search.jsp [go]").getPressed()).containsOnlyKeys("go.x", "go.y"),
                () -> assertThat(routes.get("POST /group-create.jsp [another]").getFields())
                        .containsOnlyKeys("name", "csrf").containsEntry("csrf", "t0k3n"),
                () -> assertThat(routes.get("POST /group-create.jsp [create]").isHidden("csrf")).isTrue(),
                () -> assertThat(routes.get("GET /search.jsp").getButton()).isEmpty(),
                () -> assertThat(ExploreSettings.of((Map<?, ?>) JsonText.parse("{\"base\": \"http://localhost:9090\","
                        + " \"avoid\": [\"another\"]}")).allows(routes.get("POST /group-create.jsp [another]")))
                        .isFalse());
    }
}
