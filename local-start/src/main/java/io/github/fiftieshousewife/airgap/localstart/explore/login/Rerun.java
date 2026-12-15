package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The creates run again once all have run, or the survey ended the run, and a login was found: each denied before the
 * login's token was sent, each blocked behind one that didn't pass, and each the survey left waiting for a row. The
 * login's own routes, under the path the token came from, run last, as one may end the login. A create that got a 2xx
 * isn't denied by a later try, as one sent again with only its required fields may be.
 */
public final class Rerun {

    private final String loginRoute;
    private final Collection<String> denied;
    private final Consumer<List<String>> forget;

    // forget: forgets how each create run again ended the first time
    Rerun(final String loginRoute, final Collection<String> denied, final Consumer<List<String>> forget) {
        this.loginRoute = loginRoute;
        this.denied = denied;
        this.forget = forget;
    }

    Map<String, Next> of(final List<Operation> creates, final Map<String, Next> ended, final Again run)
            throws IOException {
        final List<Operation> again = creates.stream().filter(create -> denied.contains(create.key())
                || isUnfinished(ended.get(create.key()))).collect(Collectors.toList());
        forget.accept(again.stream().map(Operation::key).collect(Collectors.toList()));
        final String shared = LoginTexts.sharedPath(creates.stream().filter(CreatesByDepth::isCreate)
                .map(Operation::key).collect(Collectors.toList()));
        final Map<String, Next> both = new LinkedHashMap<>(ended);
        both.keySet().removeAll(again.stream().map(Operation::key).collect(Collectors.toList()));
        both.putAll(run.run(again.stream().filter(create -> !ofTheLogin(create, shared)).collect(Collectors.toList())));
        both.putAll(run.run(again.stream().filter(create -> ofTheLogin(create, shared)).collect(Collectors.toList())));
        return both;
    }

    // Whether the create is the login's own, under the path the token came from, as one that invalidates it is. A path
    // every create shares, as /api, is no login's own
    private boolean ofTheLogin(final Operation create, final String shared) {
        final String under = loginRoute.substring(0, Math.max(0, loginRoute.lastIndexOf('/')));
        return under.length() > shared.length() && create.key().startsWith(under + "/");
    }

    // The path, without its method, under which the login's token came: none before a login, or if every create shares
    // it, as /api, which is no login's own
    static Optional<String> ownPath(final String loginRoute, final List<Operation> creates) {
        final String under = loginRoute.substring(0, Math.max(0, loginRoute.lastIndexOf('/')));
        final String shared = LoginTexts.sharedPath(creates.stream().filter(CreatesByDepth::isCreate)
                .map(Operation::key).collect(Collectors.toList()));
        return under.length() > shared.length() ? Optional.of(under.substring(under.indexOf(' ') + 1))
                : Optional.empty();
    }

    // Blocked behind a create that made no row, or ended at the survey waiting for one
    private static boolean isUnfinished(final Next end) {
        return end != null && (end.getStep() == Next.Step.NOT_SENT || end.getStep() == Next.Step.NEEDS_ROW);
    }

    /** Runs creates again. */
    @FunctionalInterface
    public interface Again {

        /** @param creates the creates @return how each ended @throws IOException if one couldn't be sent */
        Map<String, Next> run(List<Operation> creates) throws IOException;
    }
}
