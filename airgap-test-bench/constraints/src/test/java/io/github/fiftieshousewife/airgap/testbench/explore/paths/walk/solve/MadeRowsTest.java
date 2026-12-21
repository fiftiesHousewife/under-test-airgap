package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Prerequisites;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class MadeRowsTest {

    private static final Pattern LIST_MARKS = Pattern.compile("[\\[\\]\"]");

    private static final List<PathTo> PATHS = WalkFixtures.walker()
            .paths(Type.getInternalName(Lend.class), "create", "(Ljava/lang/String;)Ljava/util/List;");
    private static final String BODY = "{\"productId\":1,\"clientId\":2,\"externalId\":\"x\",\"day\":\"2024-05-01\"}";

    @Test
    @DisplayName("A row whose field the body must send is taken as made")
    void takesAsMadeTheRowsOfFieldsTheBodyMustSend() {
        assertThat(made().fields()).containsExactly("productId", "clientId");
    }

    @Test
    @DisplayName("Where a site needs one of two fields and the body sends both, the first it sends is taken as made")
    void takesAsMadeTheFirstOfTwoFieldsEitherOfWhichWillDo() {
        assertThat(made("{\"productId\":1,\"clientId\":2,\"groupId\":3}").fields())
                .containsExactly("productId", "clientId");
    }

    @Test
    @DisplayName("A field left out on a path that also depends on a row is a branch, not a field the body must send")
    void leavesOutARowWhoseFieldIsOnlyABranch() {
        assertThat(made("{\"productId\":1,\"clientId\":2,\"calendarId\":4}").fields())
                .doesNotContain("calendarId");
    }

    @Test
    @DisplayName("A field the body must send because of another it sends is taken as made while it sends that one")
    void takesAsMadeARowAnotherFieldNeeds() {
        assertThat(made("{\"productId\":1,\"clientId\":2,\"charges\":[1],\"linkId\":5}").fields())
                .containsExactly("productId", "clientId", "linkId");
    }

    @Test
    @DisplayName("A path that needs a row taken as made to be missing, or in the state it is made out of, is left out")
    void leavesOutThePathsTheMadeRowsRuleOut() {
        final List<String> left = messages(made().strip(PATHS));
        assertAll(
                () -> assertThat(left).doesNotContain("product.not.found", "client.not.found", "client.not.active",
                        "client.closed"),
                () -> assertThat(left).contains("group.not.found", "no.holiday", "vip.strict", "no.terms"));
    }

    @Test
    @DisplayName("A lookup of a row taken as made is one the solver evaluates as unknown, and another lookup is not")
    void knowsTheLookupsOfTheRowsTakenAsMade() {
        final List<CallTo> finds = PATHS.stream()
                .flatMap(p -> p.getConditions().stream())
                .flatMap(c -> Terms.within(c.getLeft()))
                .filter(CallTo.class::isInstance)
                .map(CallTo.class::cast)
                .filter(c -> "findById".equals(c.getName()))
                .collect(Collectors.toList());
        final MadeRows made = made();
        assertAll(
                () -> assertThat(finds).anyMatch(made::finds),
                () -> assertThat(finds.stream().filter(made::finds).map(CallTo::getOwner))
                        .allMatch(owner -> !owner.endsWith("GroupRepository")));
    }

    private static MadeRows made() {
        return made(BODY);
    }

    @SuppressWarnings("unchecked")
    private static MadeRows made(final String body) {
        return new Prerequisites(new DbRows(WalkFixtures::walker), Evaluations.mayHold(body))
                .made(PATHS, (Map<String, Object>) JsonText.parseKeepingWholeNumbers(body));
    }

    private static List<String> messages(final List<PathTo> paths) {
        return paths.stream()
                .map(p -> LIST_MARKS.matcher(String.valueOf(p.getSite().getArguments())).replaceAll(""))
                .collect(Collectors.toList());
    }
}
