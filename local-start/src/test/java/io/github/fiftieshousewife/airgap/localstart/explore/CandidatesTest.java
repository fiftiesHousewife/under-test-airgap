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
// may not send, is left out but for its own turn, so the best try is the request a page sends without it.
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
                () -> assertThat(tries.get(2)).containsEntry("name", "given").containsEntry("staff.id", "1"));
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
    // button; and the values its pages' links give, a user's name, are kept for that field elsewhere
    @Test
    void confirmsAFieldPressesTheButtonAndUsesValuesPagesGave() throws MalformedURLException {
        final Route form = new Route("POST", URI.create("http://localhost:9090/user-password.jsp").toURL())
                .pressing("update", "Update");
        form.addField("password", "");
        form.addField("passwordConfirm", "");
        final Route link = new Route("GET", URI.create("http://localhost:9090/user-groups.jsp").toURL());
        link.addField("username", "");
        final Route listed = new Route("GET", URI.create("http://localhost:9090/user-properties.jsp").toURL());
        listed.addField("username", "alice");
        final Candidates candidates = new Candidates(Collections.singletonMap("password", "known"));
        candidates.harvest("<html/>", Collections.singletonList(listed));
        final Map<String, String> best = candidates.forTry(form);
        form.tried(0, 200);
        form.tried(0, 200);
        final Map<String, String> confirmChanged = candidates.forTry(form);
        assertAll(
                () -> assertThat(best).containsEntry("password", "known").containsEntry("passwordConfirm", "known")
                        .containsEntry("update", "Update"),
                () -> assertThat(confirmChanged.get("passwordConfirm")).isNotEqualTo("known"),
                () -> assertThat(candidates.lastChanged().getKey()).isEqualTo("passwordConfirm"),
                () -> assertThat(candidates.forTry(link)).containsEntry("username", "alice"),
                () -> assertThat(candidates.lastChanged()).isNull());
    }

    // Found by the Openfire trial: each page it shows issues a new CSRF token, and a form is acted on only with the
    // latest, so the explorer's first, kept by the form, was refused
    @Test
    void givesAHiddenFieldTheLatestValueAPageGaveIt() throws MalformedURLException {
        final Route form = new Route("POST", URI.create("http://localhost:9090/group-create.jsp").toURL());
        form.addHidden("csrf", "first");
        form.addField("name", "");
        final Route later = new Route("POST", URI.create("http://localhost:9090/user-create.jsp").toURL());
        later.addHidden("csrf", "latest");
        final Candidates candidates = new Candidates(Collections.emptyMap());
        candidates.harvest("", Collections.singletonList(form));
        candidates.harvest("", Collections.singletonList(later));
        assertThat(candidates.forTry(form)).containsEntry("csrf", "latest");
    }

    // Found by the Openfire trial: once its token was right, its user-delete page, pressed with the best username,
    // deleted the admin the explorer logs in as, and every page after sent it back to the login; and its user-create
    // page, given the same name, made no user, as one by that name was there
    @Test
    void neverGivesTheSettingsValuesToARequestThatDeletesOrCreates() throws MalformedURLException {
        final Route delete = new Route("GET", URI.create("http://localhost:9090/user-delete.jsp").toURL())
                .pressing("delete", "Delete");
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
}
