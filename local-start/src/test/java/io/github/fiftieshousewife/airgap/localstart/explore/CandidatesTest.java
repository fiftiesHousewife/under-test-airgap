package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A round of tries gives every field its best value, then changes each alone; an optional field, which a script may or
// may not send, is left out but for its own turn, so the best try is the request a page sends without it, and its own
// turn sends its best value first.
class CandidatesTest {

    @Test
    void sendsAnOptionalFieldOnlyInItsOwnTurn() throws MalformedURLException {
        final Route route = new Route("GET", URI.create("http://localhost:8080/order_list.action").toURL());
        route.addField("name", "given");
        route.addOptional("staff.id");
        final Candidates candidates = new Candidates(Collections.emptyMap());
        final List<Map<String, String>> tries = new ArrayList<>();
        for (int at = 0; at < 3; at++) {
            tries.add(candidates.forTry(route));
            route.tried(0, 200);
        }
        assertAll(
                () -> assertThat(tries.get(0)).containsOnlyKeys("name").containsEntry("name", "given"),
                () -> assertThat(tries.get(1)).containsOnlyKeys("name").doesNotContainEntry("name", "given"),
                () -> assertThat(tries.get(2)).containsEntry("name", "given").containsEntry("staff.id", "airgap"));
    }

    @Test
    void givesAFieldTheValueItsNameSuggestsFirst() throws MalformedURLException {
        final Route form = new Route("POST", URI.create("http://localhost:8080/owners/new").toURL());
        form.addField("telephone", "");
        form.addField("email", "");
        form.addField("lastName", "");
        assertThat(new Candidates(Collections.emptyMap()).forTry(form)).containsEntry("telephone", "0123456789")
                .containsEntry("email", "airgap@example.invalid").containsEntry("lastName", "airgap");
    }

    // A field confirming another gets its value, and a form's button is sent pressed, so a form that checks they match
    // and acts only on its button acts
    @Test
    void confirmsAFieldAndPressesTheButton() throws MalformedURLException {
        final Route form = new Route("POST", URI.create("http://localhost:9090/user-password.jsp").toURL())
                .pressing("update", Collections.singletonMap("update", "Update"));
        form.addField("password", "");
        form.addField("passwordConfirm", "");
        final Candidates candidates = new Candidates(Collections.singletonMap("password", "known"));
        final Map<String, String> best = candidates.forTry(form);
        form.tried(0, 200);
        form.tried(0, 200);
        final Map<String, String> confirmChanged = candidates.forTry(form);
        assertAll(
                () -> assertThat(best).containsEntry("password", "known").containsEntry("passwordConfirm", "known")
                        .containsEntry("update", "Update"),
                () -> assertThat(confirmChanged.get("passwordConfirm")).isNotEqualTo("known"),
                () -> assertThat(candidates.getLastChanged().getKey()).isEqualTo("passwordConfirm"));
    }

    // The values a page's links give a field, a user's name, are tried for fields of that name elsewhere
    @Test
    void usesTheValuesPagesGave() throws MalformedURLException {
        final Route link = new Route("GET", URI.create("http://localhost:9090/user-groups.jsp").toURL());
        link.addField("username", "");
        final Route listed = new Route("GET", URI.create("http://localhost:9090/user-properties.jsp").toURL());
        listed.addField("username", "alice");
        final Candidates candidates = new Candidates(Collections.emptyMap());
        candidates.harvest(page("/users.jsp"), Collections.singletonList(listed));
        assertAll(
                () -> assertThat(candidates.forTry(link)).containsEntry("username", "alice"),
                () -> assertThat(candidates.getLastChanged()).isNull());
    }

    // A hidden field the same page, shown again, gives another value is such a token; one it gives the same, as a row's
    // id, keeps its form's own value.
    @Test
    void givesATokenTheLatestValueAPageGaveItButAnIdItsFormsOwn() throws MalformedURLException {
        final Route form = new Route("POST", URI.create("http://localhost:9090/group-create.jsp").toURL());
        form.addHidden("csrf", "f1rstT0ken");
        form.addHidden("id", "7");
        final Route again = new Route("POST", URI.create("http://localhost:9090/group-create.jsp").toURL());
        again.addHidden("csrf", "s3condT0ken");
        again.addHidden("id", "7");
        final Route other = new Route("POST", URI.create("http://localhost:9090/order-edit.jsp").toURL());
        other.addHidden("csrf", "lat3stT0ken");
        other.addHidden("id", "12");
        final Candidates candidates = new Candidates(Collections.emptyMap());
        candidates.harvest(page("/group-create.jsp"), Collections.singletonList(form));
        candidates.harvest(page("/group-create.jsp"), Collections.singletonList(again));
        candidates.harvest(page("/order-edit.jsp?id=12"), Collections.singletonList(other));
        assertThat(candidates.forTry(form)).containsEntry("csrf", "lat3stT0ken").containsEntry("id", "7");
    }

    private static Page page(final String path) throws MalformedURLException {
        return new Page(URI.create("http://localhost:9090" + path).toURL(), 200, "");
    }

    // A request that deletes or creates never gets the settings' values, so the explorer never deletes the user it logs
    // in as, nor tries to make it again; one that edits does
    @Test
    void neverGivesTheSettingsValuesToARequestThatDeletesOrCreates() throws MalformedURLException {
        final Route delete = new Route("GET", URI.create("http://localhost:9090/user-delete.jsp").toURL())
                .pressing("delete", Collections.singletonMap("delete", "Delete"));
        delete.addField("username", "admin");
        final Route edit = new Route("GET", URI.create("http://localhost:9090/user-edit.jsp").toURL());
        edit.addField("username", "");
        final Route create = new Route("GET", URI.create("http://localhost:9090/user-create.jsp").toURL());
        create.addField("username", "");
        final Candidates candidates = new Candidates(Collections.singletonMap("username", "admin"));
        assertAll(
                () -> assertThat(candidates.forTry(delete).get("username")).isNotEqualTo("admin"),
                () -> assertThat(candidates.forTry(create).get("username")).isNotEqualTo("admin"),
                () -> assertThat(candidates.forTry(edit)).containsEntry("username", "admin"));
    }

    // A route that gains a field after a try starts its rounds again, so the next try sends the field's best value
    @Test
    void startsItsRoundsAgainWhenARouteGainsAField() throws MalformedURLException {
        final Route occupants = new Route("GET", URI.create("http://localhost:9090/occupants.jsp").toURL());
        final Candidates candidates = new Candidates(Collections.emptyMap());
        candidates.forTry(occupants);
        occupants.tried(0, 500);
        occupants.addField("roomJID", "lobby");
        assertThat(candidates.forTry(occupants)).containsEntry("roomJID", "lobby");
    }

    // Two pages each giving their forms one token, not the same, find it; a page of rows, each form with its own id, or
    // a UUID, doesn't
    @Test
    void findsATokenFromTwoPagesButNotRowsIds() throws MalformedURLException {
        final Candidates candidates = new Candidates(Collections.emptyMap());
        candidates.harvest(page("/groups.jsp"), Arrays.asList(hidden("/group-delete.jsp", "csrf", "Ab3dEf6hIj"),
                hidden("/order-edit.jsp", "key", "row0000001x"), hidden("/order-delete.jsp", "key", "row0000002x")));
        candidates.harvest(page("/users.jsp"), Arrays.asList(hidden("/user-delete.jsp", "csrf", "Zy9xWv8uTs"),
                hidden("/order-view.jsp", "key", "row0000003x"), hidden("/order-copy.jsp", "key", "row0000004x"),
                hidden("/item.jsp", "uuid", "123e4567-e89b-12d3-a456-426614174000")));
        candidates.harvest(page("/items.jsp"), Collections.singletonList(
                hidden("/item.jsp", "uuid", "223e4567-e89b-12d3-a456-426614174000")));
        final Route form = hidden("/group-delete.jsp", "csrf", "Ab3dEf6hIj");
        form.addHidden("key", "row0000001x");
        form.addHidden("uuid", "123e4567-e89b-12d3-a456-426614174000");
        assertThat(candidates.forTry(form)).containsEntry("csrf", "Zy9xWv8uTs").containsEntry("key", "row0000001x")
                .containsEntry("uuid", "123e4567-e89b-12d3-a456-426614174000");
    }

    private static Route hidden(final String path, final String name, final String value)
            throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:9090" + path).toURL());
        route.addHidden(name, value);
        return route;
    }

    // A hidden field takes a cookie of its name; a field never seen hidden, such as a login's user, never does
    @Test
    void takesAHiddenFieldsValueFromACookieOfItsName() throws MalformedURLException {
        final Map<String, String> jar = new HashMap<>();
        jar.put("csrf", "fromTheCookie1");
        jar.put("username", "remembered");
        final Candidates candidates = new Candidates(Collections.emptyMap(),
                name -> Optional.ofNullable(jar.get(name)));
        final Route form = hidden("/group-delete.jsp", "csrf", "fromTheForm22");
        form.addField("username", "");
        candidates.harvest(page("/groups.jsp"), Collections.singletonList(form));
        assertThat(candidates.forTry(form)).containsEntry("csrf", "fromTheCookie1")
                .doesNotContainEntry("username", "remembered");
    }
}
