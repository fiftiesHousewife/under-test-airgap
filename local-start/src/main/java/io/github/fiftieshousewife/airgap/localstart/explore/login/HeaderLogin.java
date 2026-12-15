package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesByDepth;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.SentMessages;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * A login by a header a request filter reads, as two-factor login is: once a create was denied with a 401 or a 403,
 * each create denied, and each blocked behind one that didn't pass, is run again once all the creates have run, with a
 * header the application's filters read (see FilterHeaders) and the explorer doesn't send, set to the newest token a
 * create's 2xx response returned to a request that sent a code the application sent out by mail or SMS: a text of 16
 * characters or more with no spaces, which the request didn't send. A token a login by password returns, as a basic
 * login's key, is not one. A create that got a 2xx isn't denied by a later try, as one sent again with only its
 * required fields may be. The login's own routes run again last, as one may end it. Once only, and only if both were
 * found.
 */
public final class HeaderLogin {

    private final Set<String> denied = new LinkedHashSet<>();
    private final Set<String> passed = new LinkedHashSet<>();
    private final Collection<String> headers;
    private final BiPredicate<String, String> keep;
    private final Predicate<Collection<String>> sentOut;
    private String token;
    private String loginRoute = "";

    HeaderLogin(final Collection<String> headers, final BiPredicate<String, String> keep,
            final Predicate<Collection<String>> sentOut) {
        this.headers = headers;
        this.keep = keep;
        this.sentOut = sentOut;
    }

    /**
     * @param start the application's start command
     * @param folder the loop's folder, where the stand-ins' logs of the messages the application sent out are
     * @param keep sets a header on every later request, returning false for one the explorer sends already
     * @return the login by the headers the application's filters read
     */
    public static HeaderLogin of(final List<String> start, final File folder, final BiPredicate<String, String> keep) {
        return new HeaderLogin(new FilterHeaders(ProgramCommand.classPath(start)).of(Places.mainClass(start)), keep,
                values -> SentMessages.holdsCode(folder, values));
    }

    /**
     * @param sender sends each create's try
     * @return the sender, each response it gets read for whether the try was denied, and for a token
     */
    public CreatesRun.Sender watching(final CreatesRun.Sender sender) {
        return (route, body, request) -> {
            final TrySent sent = sender.send(route, body, request);
            saw(route, sent, body.values());
            return sent;
        };
    }

    private void saw(final String route, final TrySent response, final Collection<String> sent) {
        if (isDenial(response.getStatus()) && !passed.contains(route)) {
            denied.add(route);
        } else if (response.getStatus() / 100 == 2) {
            passed.add(route);
            denied.remove(route);
            LoginTexts.tokenIn(response.getText()).filter(found -> !sent.contains(found) && sentOut.test(sent))
                    .ifPresent(found -> {
                        token = found;
                        loginRoute = route;
                    });
        }
    }

    /**
     * @param creates the creates to run, as the document lists them
     * @param run runs the creates it is given: all of them, then, after the login, those denied or blocked, the login's
     *     own last
     * @param forget forgets how each create run again ended the first time
     * @return how each create ended, those run again as they ended after the login
     * @throws IOException if a create couldn't be sent
     */
    public Map<String, Next> after(final List<Operation> creates, final Again run,
            final Consumer<List<String>> forget) throws IOException {
        final Map<String, Next> ended = run.run(creates);
        if (token == null || denied.isEmpty() || headers.stream().noneMatch(header -> keep.test(header, token))) {
            return ended;
        }
        final List<Operation> again = creates.stream().filter(create -> denied.contains(create.key())
                || isBlocked(ended.get(create.key()))).collect(Collectors.toList());
        forget.accept(again.stream().map(Operation::key).collect(Collectors.toList()));
        final String shared = LoginTexts.sharedPath(creates.stream().filter(CreatesByDepth::isCreate)
                .map(Operation::key).collect(Collectors.toList()));
        final Map<String, Next> both = new LinkedHashMap<>(ended);
        both.keySet().removeAll(again.stream().map(Operation::key).collect(Collectors.toList()));
        both.putAll(run.run(again.stream().filter(create -> !ofTheLogin(create, shared)).collect(Collectors.toList())));
        both.putAll(run.run(again.stream().filter(create -> ofTheLogin(create, shared)).collect(Collectors.toList())));
        return both;
    }

    // Whether the create is the login's own, under the path the token came from, as one that invalidates it is: run
    // last, as it may end the login. A path every create shares, as /api, is no login's own
    private boolean ofTheLogin(final Operation create, final String shared) {
        final String under = loginRoute.substring(0, Math.max(0, loginRoute.lastIndexOf('/')));
        return under.length() > shared.length() && create.key().startsWith(under + "/");
    }

    private static boolean isBlocked(final Next end) {
        return end != null && end.getStep() == Next.Step.BLOCKED;
    }

    private static boolean isDenial(final int status) {
        return status == 401 || status == 403;
    }

    /** Runs creates again. */
    @FunctionalInterface
    public interface Again {

        /** @param creates the creates @return how each ended @throws IOException if one couldn't be sent */
        Map<String, Next> run(List<Operation> creates) throws IOException;
    }
}
