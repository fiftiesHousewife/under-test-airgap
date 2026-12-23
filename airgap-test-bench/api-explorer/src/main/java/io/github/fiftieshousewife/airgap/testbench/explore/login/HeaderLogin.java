package io.github.fiftieshousewife.airgap.testbench.explore.login;

import io.github.fiftieshousewife.airgap.testbench.classpath.Places;
import io.github.fiftieshousewife.airgap.testbench.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.login.LoginSteps.Step;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * A login by a header a request filter reads, as two-factor login is. Once a create's 2xx response returns a token to
 * a request that sent a code the application sent out by mail or SMS, which the request didn't send, every later
 * request sends it in a header the application's filters read (see FilterHeaders). A token a login by password returns
 * is not one. A request denied once the token is sent, as after one that ends the login, logs in again if the denial
 * is the login's (see LoginDenials): it asks for a code, sends it back (see LoginSteps) and sends the request once
 * more; a route still denied after a login again doesn't log in again. A token found in the survey, after creates
 * were denied, ends the run at the survey: each denied, waiting for a row or blocked then runs again (see Rerun).
 */
public final class HeaderLogin {
    private final Set<String> denied = new LinkedHashSet<>();
    private final Set<String> passed = new LinkedHashSet<>();
    private final Set<String> deniedLoggedIn = new HashSet<>();
    private final Map<String, Step> passedSteps = new LinkedHashMap<>();
    private final LoginDenials denials = new LoginDenials();
    private final LoginToken token;
    private final Mailbox mailbox;
    private String loginRoute = "";
    private Optional<LoginSteps> steps = Optional.empty();
    private boolean failedAgain;
    private boolean rerun;

    HeaderLogin(final Collection<String> headers, final BiPredicate<String, String> keep, final Mailbox mailbox) {
        this.token = new LoginToken(headers, keep);
        this.mailbox = mailbox;
    }

    /**
     * @param keep sets a header on every later request in place of one set before; false for one the explorer sends
     * @return the login by the headers the application's filters read, the messages it sent read from the loop's folder
     */
    public static HeaderLogin of(final List<String> start, final File folder, final BiPredicate<String, String> keep) {
        return new HeaderLogin(new FilterHeaders(ProgramCommand.classPath(start)).of(Places.mainClass(start)), keep,
                new StandInMailbox(folder));
    }

    /** @param sender sends each try @return it, each response read for a denial and for a token (see the class's) */
    public CreatesRun.Sender watching(final CreatesRun.Sender sender) {
        return (route, body, request) -> {
            final Step step = new Step(route, body, request);
            final TrySent seen = sent(sender, step, sender.send(route, body, request));
            saw(step, seen);
            return seen;
        };
    }

    // The response, or, for a try denied once the token is sent, the response to it sent again after a login again
    private TrySent sent(final CreatesRun.Sender sender, final Step step, final TrySent first) throws IOException {
        if (!denials.isLogins(first) || deniedLoggedIn.contains(step.getRoute()) || !loggedInAgain(sender)) {
            return first;
        }
        final TrySent again = sender.send(step.getRoute(), step.getBody(), ServerFaults.withoutId(step.getRequest()));
        if (LoginDenials.isDenial(again.getStatus())) {
            deniedLoggedIn.add(step.getRoute());
        }
        return again;
    }

    /**
     * @param creates the creates, as the document lists them, all run by run, then those to run again (see Rerun)
     * @param forget forgets how each create run again ended the first time
     * @return how each create ended, those run again as they ended after the login
     * @throws IOException if a create couldn't be sent
     */
    public Map<String, Next> after(final List<Operation> creates, final Rerun.Again run,
            final Consumer<List<String>> forget) throws IOException {
        final Map<String, Next> ended = run.run(creates);
        rerun = true;
        return denied.isEmpty() || !token.isSent() ? ended
                : new Rerun(loginRoute, denied, forget).of(creates, ended, run);
    }

    /** @return whether the survey ends the run: a token came after creates were denied, which run again with it */
    public boolean endsTheSurvey() {
        return !rerun && token.isSent() && !denied.isEmpty();
    }

    /** @param creates the creates @return the path the login's token came from, if its own (see Rerun#ownPath) */
    public Optional<String> ownPath(final List<Operation> creates) {
        return Rerun.ownPath(loginRoute, creates);
    }

    private boolean loggedInAgain(final CreatesRun.Sender sender) throws IOException {
        if (!token.isSent() || !steps.isPresent() || failedAgain) {
            return false;
        }
        token.dropped();
        failedAgain = !token.renewed(steps.get().again(sender));
        return !failedAgain;
    }

    private void saw(final Step step, final TrySent response) {
        final String route = step.getRoute();
        if (!token.isTaken()) {
            denials.before(response);
        }
        if (LoginDenials.isDenial(response.getStatus()) && !passed.contains(route)) {
            denied.add(route);
        } else if (response.getStatus() / 100 == 2) {
            keptPassing(step, response);
        }
    }

    // A 2xx's step kept, newest last; a token it returned to a mailed code is the login's
    private void keptPassing(final Step step, final TrySent response) {
        final String route = step.getRoute();
        passed.add(route);
        denied.remove(route);
        passedSteps.remove(route);
        passedSteps.put(route, step);
        LoginTexts.tokenIn(response.getText()).filter(found -> !step.getBody().containsValue(found)
                && mailbox.holdsCode(step.getBody().values())).ifPresent(ignoredFound -> loggedIn(step, response));
    }

    private void loggedIn(final Step validated, final TrySent response) {
        loginRoute = validated.getRoute();
        LoginTexts.tokenIn(response.getText()).ifPresent(token::took);
        token.cameIn(LoginTexts.tokenNameIn(response.getText()));
        steps = LoginSteps.after(passedSteps.values(), validated, mailbox);
    }

    /** Writes the login for the generated tests to replay, or removes an earlier run's. @throws IOException if not */
    public void writeInto(final File folder) throws IOException {
        RecordedLogin.write(folder, token.isSent() ? steps.flatMap(each -> each.recorded(token)) : Optional.empty());
    }
}
