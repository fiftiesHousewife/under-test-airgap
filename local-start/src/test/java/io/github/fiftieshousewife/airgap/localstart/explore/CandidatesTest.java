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
}
