package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.function.Predicate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OfflineTest {

    private static CallTo.CallToBuilder call(final String owner, final String name) {
        return CallTo.builder()
                .owner(owner)
                .name(name)
                .descriptor("()Ljava/lang/Object;")
                .arguments(Collections.emptyList());
    }

    private static boolean decides(final Term left, final Object right) {
        return Offline.decides(new Condition("!=", left, new Const(right)), ignoredOwner -> false);
    }

    @Test
    @DisplayName("A condition reading no request is judged on constants, but not where a call reads a library's state")
    void judgesConstantsButNotState() {
        final Term found = call("java/util/Optional", "ofNullable")
                .arguments(Collections.singletonList(new Const(null)))
                .build();
        final Term user = call("org/springframework/security/core/context/SecurityContextHolder", "getContext").build();
        assertAll(
                () -> assertThat(decides(call("java/util/Optional", "isPresent").receiver(found).build(), 0)).isTrue(),
                () -> assertThat(decides(call("x/Context", "getUser").receiver(user).build(), null)).isFalse());
    }

    @Test
    @DisplayName("A library's static is judged offline, the application's own not")
    void judgesALibrarysStaticButNotTheApplications() {
        final Term sent = new BodyRead(new Const("enabled"), null, "get");
        final Predicate<String> application = "a/Validator"::equals;
        assertAll(
                () -> assertThat(Offline.decides(new Condition("!=", call("java/lang/Boolean", "equals")
                        .receiver(new StaticRead("java/lang/Boolean", "TRUE"))
                        .arguments(Collections.singletonList(sent))
                        .build(), new Const(0)), application)).isTrue(),
                () -> assertThat(Offline.decides(new Condition("!=", call("java/util/Set", "contains")
                        .receiver(new StaticRead("a/Validator", "SUPPORTED"))
                        .arguments(Collections.singletonList(sent))
                        .build(), new Const(0)), application)).isFalse());
    }
}
