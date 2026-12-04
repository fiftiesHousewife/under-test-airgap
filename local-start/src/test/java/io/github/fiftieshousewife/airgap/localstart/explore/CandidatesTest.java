package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A round of tries gives every field its best value, then changes each alone; an optional field, which a script may or
// may not send, is left out but for its own turn, so the best try is the request a page sends without it, and its own
// turn sends its best value first: found by the Openfire trial, whose room pages were sent a made-up room's name.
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

    // Found by the Openfire trial: its user forms check the password and its confirmation match, and act only on their
    // button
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
                () -> assertThat(candidates.lastChanged().getKey()).isEqualTo("passwordConfirm"));
    }

    // Found by the Openfire trial: the values its pages' links give, a user's name, are kept for that field elsewhere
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
                () -> assertThat(candidates.lastChanged()).isNull());
    }

    // Found by the Openfire trial: each page it shows issues a new CSRF token, and a form is acted on only with the
    // latest, so the explorer's first, kept by the form, was refused. A hidden field the same page, shown again, gives
    // another value is such a token; one it gives the same, as a row's id, keeps its form's own value.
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

    // Found by the Openfire trial: once its token was right, its user-delete page, pressed with the best username,
    // deleted the admin the explorer logs in as, and every page after sent it back to the login; and its user-create
    // page, given the same name, made no user, as one by that name was there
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

    // Found by the Openfire trial: its room page, tried bare from its web app's descriptor, then linked with ?roomJID=,
    // was sent a made-up room in the field's own turn, its best never sent; a field gained starts the rounds again
    @Test
    void startsItsRoundsAgainWhenARouteGainsAField() throws MalformedURLException {
        final Route occupants = new Route("GET", URI.create("http://localhost:9090/occupants.jsp").toURL());
        final Candidates candidates = new Candidates(Collections.emptyMap());
        candidates.forTry(occupants);
        occupants.tried(0, 500);
        occupants.addField("roomJID", "lobby");
        assertThat(candidates.forTry(occupants)).containsEntry("roomJID", "lobby");
    }
}
