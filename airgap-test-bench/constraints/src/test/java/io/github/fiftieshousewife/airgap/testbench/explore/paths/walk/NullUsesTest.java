package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mappings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NullUsesTest {

    private static final String CREATE = "(Ljava/lang/String;)V";

    private static List<String> nullUses(final Class<?> type) {
        return WalkFixtures.paths(type, "create", CREATE)
                .stream()
                .filter(p -> Site.NULL_USE.equals(p.getSite().getKind()))
                .map(p -> p.getSite().getWhere() + " " + p.getSite().getArguments())
                .collect(Collectors.toList());
    }

    @Test
    @DisplayName("A call on a member the body may lack is a site, reached where the member is null")
    void findsACallOnAMemberTheBodyMayLack() {
        final List<PathTo> uses = WalkFixtures.paths(Loans.class, "create", CREATE)
                .stream()
                .filter(p -> Site.NULL_USE.equals(p.getSite().getKind()))
                .collect(Collectors.toList());
        assertThat(uses).anyMatch(p -> "Loans.create:18".equals(p.getSite().getWhere())
                && p.getConditions().toString().contains("body[clientId] == null"));
    }

    @Test
    @DisplayName("A member checked present before the call, in the method or in a method it called, gives no null use")
    void findsNoNullUseOfAMemberCheckedBefore() {
        final List<String> uses = nullUses(Mappings.class);
        assertAll(
                () -> assertThat(uses).noneMatch(u -> u.startsWith("Mappings.checkItem:64")),
                () -> assertThat(uses).noneMatch(u -> u.startsWith("Mappings.readItems:")));
    }

    @Test
    @DisplayName("A member used once gives no null use where it is used again")
    void findsNoNullUseOfAMemberUsedBefore() {
        assertThat(nullUses(Ordered.class)).noneMatch(u -> u.startsWith("Ordered.later:20 [body[b]]"));
    }

    @Test
    @DisplayName("A member passed to a method that calls on it is a null use, unless checked first or never absent")
    void findsANullUseOfAMemberPassedOn() {
        assertThat(nullUses(Ordered.PassedOn.class)).singleElement()
                .asString()
                .contains("amountOf:")
                .endsWith(" [body[principal]]");
    }

    @Test
    @DisplayName("A member read through the JSON object's view as a map may be absent too")
    void findsANullUseOfAMemberReadThroughAMap() {
        assertThat(nullUses(Ordered.AsMap.class)).singleElement()
                .asString()
                .endsWith(" [body[order]]");
    }

    @Test
    @DisplayName("A member of each item of a list read as a Java list, in a lambda, may be absent too")
    void findsANullUseOfAnItemsMemberInALambda() {
        assertThat(nullUses(Ordered.AsList.class)).singleElement()
                .asString()
                .endsWith(" [body[items[].order]]");
    }
}
