package io.github.fiftieshousewife.airgap.testbench.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A form's fields are its inputs, by name, with the values the page gives them, but none a template fills in, and a
// form with named buttons is a route for each, sent as a browser sends the button pressed (an image's as the point
// clicked), but not one whose words say it only leaves the form: a cancel is left out, a sendFeedback isn't. A word to
// avoid keeps the explorer from pressing a button it names.
// An address a template writes is made plain, or passed over when only the rendered page knows it: Thymeleaf's links
// unwrapped, a JSP's context path dropped, an expression in a query left as an empty value.
class FormFieldsTest {
    private static final String PAGE = "<form action=\"order-create.jsp\" method=\"post\"><input name=\"name\">"
            + "<input type=\"hidden\" name=\"_csrf\" value=\"t0k3n\"><input type=\"submit\" name=\"create\""
            + " value=\"Create\"><button name=\"another\">Create another</button><input type=\"submit\""
            + " name=\"cancel\" value=\"Cancel\"><input type=\"submit\" name=\"sendFeedback\" value=\"Send\"></form>"
            + "<form action=\"search.jsp\"><input name=\"q\"><input type=\"image\" name=\"go\" src=\"go.png\"></form>"
            + "<form action=\"order-edit.jsp\" method=\"post\">"
            + "<input type=\"hidden\" name=\"_csrf\" value=\"${_csrf.token}\">"
            + "<input name=\"id\" value=\"<%= order.getId() %>\"><input name=\"note\" value=\"{{note}}\"></form>";

    private static Map<String, Route> routes() throws MalformedURLException {
        return PageReader.routes(new Page(URI.create("http://localhost:8080/orders.jsp").toURL(), 200, PAGE)).stream()
                .collect(Collectors.toMap(Route::key, Function.identity(), (one, ignoredOther) -> one));
    }

    @Test
    void makesARouteForEachNamedButtonButOneThatLeaves() throws MalformedURLException {
        final Map<String, Route> routes = routes();
        assertAll(
                () -> assertThat(routes.keySet()).contains("POST /order-create.jsp [create]",
                        "POST /order-create.jsp [another]", "POST /order-create.jsp [sendFeedback]")
                        .noneMatch(key -> key.contains("cancel")).doesNotContain("POST /order-create.jsp"),
                () -> assertThat(routes.get("POST /order-create.jsp [create]").getPressed())
                        .containsEntry("create", "Create").hasSize(1),
                () -> assertThat(routes.get("GET /search.jsp [go]").getPressed()).containsOnlyKeys("go.x", "go.y"),
                () -> assertThat(routes.get("POST /order-create.jsp [another]").getFields())
                        .containsOnlyKeys("name", "_csrf").containsEntry("_csrf", "t0k3n"),
                () -> assertThat(routes.get("POST /order-create.jsp [create]").inputOf("_csrf")).isEqualTo("hidden"),
                () -> assertThat(routes.get("GET /search.jsp").getButton()).isEmpty());
    }

    @Test
    void takesNoValueATemplateFillsIn() throws MalformedURLException {
        assertThat(routes().get("POST /order-edit.jsp").getFields()).containsEntry("_csrf", "").containsEntry("id", "")
                .containsEntry("note", "");
    }

    @Test
    void neverPressesAButtonAWordToAvoidNames() throws MalformedURLException {
        final ExploreSettings settings = ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"avoid\": [\"another\"]}"));
        final Map<String, Route> routes = routes();
        assertAll(
                () -> assertThat(SentRoutes.allows(settings, routes.get("POST /order-create.jsp [another]"))).isFalse(),
                () -> assertThat(SentRoutes.allows(settings, routes.get("POST /order-create.jsp [create]"))).isTrue());
    }

    @Test
    void makesATemplatesAddressPlainOrPassesItOver() {
        assertAll(
                () -> assertThat(Templates.plain("@{/owners/new}")).isEqualTo("/owners/new"),
                () -> assertThat(Templates.plain("@{/owners(lastName=${name})}")).isEqualTo("/owners"),
                () -> assertThat(Templates.plain("${pageContext.request.contextPath}/item.action?id=${row.id}"))
                        .isEqualTo("/item.action?id="),
                () -> assertThat(Templates.plain("list.action")).isEqualTo("list.action"),
                () -> assertThat(Templates.plain("/vets.html?page=__${i}__")).isEqualTo("/vets.html?page="),
                () -> assertThat(Templates.plain("@{__${owner.id}__/edit}")).isNull(),
                () -> assertThat(Templates.plain("/owners/{ownerId}/pets/new")).isNull(),
                () -> assertThat(Templates.plain("@{")).isNull());
    }
}
