package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;

final class TermFixtures {

    private TermFixtures() {
    }

    static Term field(final String name) {
        return new BodyRead(new Const(name), null, "get");
    }

    static CallTo call(final Term receiver, final Term... arguments) {
        return CallTo.builder()
                .owner("a/B")
                .name("m")
                .descriptor("()V")
                .receiver(receiver)
                .arguments(arguments.length == 0 ? Collections.emptyList() : Arrays.asList(arguments))
                .build();
    }

    static Term chain(final int links) {
        Term t = new Param(1);
        for (int i = 0; i < links; i++) {
            t = new Operation("+", t, new Const((long) i));
        }
        return t;
    }
}
