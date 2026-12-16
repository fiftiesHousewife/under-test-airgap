package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.CheckedRequired;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ReadRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.Builder;

/**
 * A create sent to the application: each try's body sent, its SQL read, the next try chosen (see {@link CreateTries})
 * until the tries end. A lookup no row met is handed to the rows; the table its INSERTs reached is kept, for the order
 * of the creates (see {@link CreatesInOrder}); a try that failed on a row's state is sent again once the row is in it.
 */
@Builder
public final class RequestedCreate implements CreateRun {

    private static final String EMPTY_OBJECT = "{}";
    private static final int MOST_TRIES = 60;
    private static final String OUT_OF_TRIES = "the create's tries ran out before any reached a 2xx";
    private final String route;
    private final CreateTries tries;
    private final Function<Map<String, String>, TrySent> sender;
    private final TryReading reading;
    @Builder.Default private final Predicate<TryOutcome> states = ignored -> false;
    @Builder.Default private final Function<Fault, Map<String, String>> nullKeys = ignored -> Collections.emptyMap();
    @Builder.Default
    private final BiFunction<Fault, Set<String>, List<Rule>> codeValues =
            (ignored, ignoredPaths) -> Collections.emptyList();
    @Builder.Default
    private final Function<Fault, Map<String, Declared>> codeChecks = ignored -> Collections.emptyMap();
    @Builder.Default private final Function<String, Optional<String>> examples = ignored -> Optional.empty();
    @Builder.Default private final MadeRows made = new MadeRows();
    @Builder.Default private final List<String> unreadMandatory = Collections.emptyList();
    private final AtomicReference<String> tableReached = new AtomicReference<>("");
    @Builder.Default private final CreateRules model = new CreateRules();
    @Builder.Default private final int mostTries = MOST_TRIES;
    private final AtomicInteger triesSent = new AtomicInteger();

    @Override
    public String name() {
        return route;
    }

    @Override
    public String reached() {
        return tableReached.get();
    }

    // Run again after it ended needing a row, it sends its last body again, so its lookup asks for the row again. Once
    // made, the body with only its required fields is sent once, and its response kept, whatever it is
    @Override
    public Next run(final RowMaker rows) {
        Next next = Next.send(tries.body());
        while (next.getStep() == Next.Step.SEND) {
            next = triesSent.getAndIncrement() < mostTries ? sent(next) : Next.stopped(OUT_OF_TRIES);
            if (next.getStep() == Next.Step.NEEDS_ROW) {
                next = given(rows.make(next.getNeeded()));
            }
        }
        return next.getStep() == Next.Step.SUCCEEDED ? next.withUnreadMandatory(unreadMandatory)
                .withRequiredOnly(tries.requiredOnly().map(sender).map(TrySent::getStatus).orElse(0)) : next;
    }

    // The next try once the lookup has a row: with the row's id if one was made, else as the last, which then finds it
    private Next given(final GivenRow row) {
        if (row.getEnd() != null) {
            return row.getEnd();
        }
        return row.getId() == null ? Next.send(tries.body()) : tries.rowMade(row.getId());
    }

    private Next sent(final Next next) {
        final Map<String, String> body = made.pointed(next.getBody());
        final TryOutcome outcome = outcomeOf(sender.apply(body)).toBuilder().body(body).build();
        if (outcome.getReached() != null) {
            tableReached.set(outcome.getReached());
        }
        if (outcome.getStatus() / 100 == 2 && outcome.getMadeIn() != null) {
            made.made(outcome.getMadeIn(), route, this::madeAgain);
        }
        return states.test(outcome) ? next : tries.after(outcome);
    }

    // The status of the body that made a row sent again with fresh markers, and once more with a fresh marker for each
    // value that broke a unique key, as an example a field was sent does
    private int madeAgain() {
        final Map<String, String> body = tries.again(Collections.emptySet());
        final TrySent sent = sender.apply(body);
        final Set<String> clashes = sent.getStatus() / 100 == 2 ? Collections.emptySet()
                : reading.of(sent, body.values()).getClashes();
        return clashes.isEmpty() ? sent.getStatus() : sender.apply(tries.again(clashes)).getStatus();
    }

    // The try read, with each field's values and limits from the create's rules (see CreateRules), which each try adds
    // to, and the fields it lacked: those read at a fault's frame and those its validators require (CheckedRequired)
    private TryOutcome outcomeOf(final TrySent sent) {
        final TryOutcome read = withTable(sent, reading.of(sent, tries.traced()));
        final Map<String, Declared> checks = read.getFault() == null ? Collections.emptyMap()
                : codeChecks.apply(read.getFault());
        final Map<String, String> missing = read.getFault() == null ? new LinkedHashMap<>()
                : new LinkedHashMap<>(nullKeys.apply(read.getFault()));
        sent.getMissing().forEach(missing::putIfAbsent);
        CheckedRequired.of(tries.body().keySet(), checks).forEach(missing::putIfAbsent);
        missing.keySet().removeIf(name -> underSentValue(name, tries.body()));
        final Map<String, String> documented = new LinkedHashMap<>();
        missing.keySet().forEach(name -> exampleOf(name, checks).ifPresent(example -> documented.put(name, example)));
        model.add(codeValues.apply(read.getFault(), tries.paths()));
        model.add(ReadRules.checked(checks, tries.body().keySet(), route));
        return read.toBuilder().missing(missing).documented(documented)
                .codeChecks(model.limitsByPath(tries.paths(), tries.body()))
                .codeValues(model.candidatesByPath(tries.paths(), tries.body())).build();
    }

    // A 2xx whose INSERTs bound none of the traced values made its row where they bound the body's (TryReading#madeBy)
    private TryOutcome withTable(final TrySent sent, final TryOutcome read) {
        return read.getStatus() / 100 != 2 || read.getMadeIn() != null ? read
                : read.toBuilder().madeIn(reading.madeBy(sent, tries.body().values()).orElse(null)).build();
    }

    // A name under a field sent a value (not an empty object, a map's key), or a list sent items of, was sent
    static boolean underSentValue(final String name, final Map<String, String> sent) {
        return sent.entrySet().stream().anyMatch(field -> name.startsWith(field.getKey() + ".")
                && !EMPTY_OBJECT.equals(field.getValue()) || field.getKey().startsWith(name + "["));
    }

    // A value meeting the code's checks on a field the try lacked, else the example the document gives its name
    private Optional<String> exampleOf(final String name, final Map<String, Declared> checks) {
        final Optional<String> checked = CheckedRequired.example(checks.get(name));
        return checked.isPresent() ? checked : examples.apply(name);
    }
}
