package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Outcomes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflecting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.Map;

// What a solve of one create holds: the application's classes and loader, the handler's object and the request's
// arguments, the stand-in database's rows, and the parts that evaluate a condition on the body and edit it
final class Solve {

    static final Object UNKNOWN = Outcomes.UNKNOWN;
    static final Object THROWS = Outcomes.THROWS;
    final ClassLoader app;
    final Object self;
    final Map<Integer, Object> realArgs;
    final Walker walker;
    final Calling calling;
    final DbRows rows;
    final BodyEdits bodyEdits = new BodyEdits(this);
    final Edits edits = new Edits(this);
    final Reflecting reflecting;
    final BodyVersions versions = new BodyVersions(this);
    final Evaluating evaluating = new Evaluating(this);
    final Merges merges = new Merges(this);
    Map<String, Object> body;
    Map<String, Object> exampleBody;
    int bodyAt = -1;
    String key;
    long deadline = Long.MAX_VALUE;
    MadeRows made = MadeRows.NONE;
    final HandlerCall call;

    Solve(final InAppSolver lasting, final HandlerCall call) {
        this.call = call;
        this.app = call.getApp();
        this.self = call.getSelf();
        this.realArgs = call.getRealArgs();
        this.walker = lasting.walker;
        this.rows = lasting.rows;
        this.calling = new Calling(this);
        this.reflecting = new Reflecting(app, walker, lasting.reflections);
    }

    // What the solver keeps from one solve to the next that a new row or a new term would make wrong
    void forgetEarlierSolves() {
        EachKeys.forget();
        rows.forgetIds();
    }
}
