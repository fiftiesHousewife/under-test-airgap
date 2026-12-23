package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.io.UnsupportedEncodingException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

final class Sessions {

    static final PrintStream DISCARDED = quietStream();

    private Sessions() {
    }

    @SuppressWarnings("unchecked")
    static Solve on(final String body) {
        final HandlerCall call = HandlerCall.builder()
                .app(Sessions.class.getClassLoader())
                .self(null)
                .realArgs(Collections.emptyMap())
                .build();
        final Solve solve = new Solve(new InAppSolver(WalkFixtures.walker()), call, DISCARDED);
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(body);
        solve.exampleBody = solve.body;
        return solve;
    }

    static Term field(final String name) {
        return new BodyRead(new Const(name), null, "get");
    }

    static Term has(final String name) {
        return new BodyRead(new Const(name), null, "has");
    }

    static PathTo path(final Condition... conditions) {
        return new PathTo(Arrays.asList(conditions), Site.builder()
                .where("Handler.create:1")
                .kind("throw")
                .code(new Const("error.invalid"))
                .arguments(Collections.emptyList())
                .build());
    }

    private static PrintStream quietStream() {
        try {
            return new PrintStream(new ByteArrayOutputStream(), true, "UTF-8");
        } catch (UnsupportedEncodingException unknown) {
            throw new UncheckedIOException(unknown);
        }
    }
}
