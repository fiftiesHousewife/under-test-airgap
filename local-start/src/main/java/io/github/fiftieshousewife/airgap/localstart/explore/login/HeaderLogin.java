package io.github.fiftieshousewife.airgap.localstart.explore.login;

import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A login by a header a request filter reads, as two-factor login is: a create denied with a 401 or a 403 is run
 * again once all the creates have run, with a header the application's filters read (see FilterHeaders) and the
 * explorer doesn't send, set to the newest token a create's 2xx response returned: a text of 16 characters or more
 * with no spaces, which the request didn't send. Once only, and only if both were found.
 */
public final class HeaderLogin {

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9._~+/=-]{16,}");
    private final Set<String> denied = new LinkedHashSet<>();
    private final Collection<String> headers;
    private final BiPredicate<String, String> keep;
    private String token;

    HeaderLogin(final Collection<String> headers, final BiPredicate<String, String> keep) {
        this.headers = headers;
        this.keep = keep;
    }

    /**
     * @param start the application's start command
     * @param keep sets a header on every later request, returning false for one the explorer sends already
     * @return the login by the headers the application's filters read
     */
    public static HeaderLogin of(final List<String> start, final BiPredicate<String, String> keep) {
        return new HeaderLogin(new FilterHeaders(ProgramCommand.classPath(start)).of(Places.mainClass(start)), keep);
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
        if (response.getStatus() == 401 || response.getStatus() == 403) {
            denied.add(route);
        } else if (response.getStatus() / 100 == 2) {
            denied.remove(route);
            tokenIn(response.getText()).filter(found -> !sent.contains(found)).ifPresent(found -> token = found);
        }
    }

    /**
     * @param creates the creates to run, as the document lists them
     * @param run runs the creates it is given, the first time all of them, then only those denied
     * @return how each create ended, those denied as they ended when run again after the login
     * @throws IOException if a create couldn't be sent
     */
    public Map<String, Next> after(final List<Operation> creates, final Again run) throws IOException {
        final Map<String, Next> ended = run.run(creates);
        if (token == null || denied.isEmpty() || headers.stream().noneMatch(header -> keep.test(header, token))) {
            return ended;
        }
        final Map<String, Next> both = new LinkedHashMap<>(ended);
        both.putAll(run.run(creates.stream().filter(create -> denied.contains(create.key()))
                .collect(Collectors.toList())));
        return both;
    }

    private static Optional<String> tokenIn(final String body) {
        try {
            final Object parsed = JsonText.parse(body);
            return parsed instanceof Map ? ((Map<?, ?>) parsed).values().stream().filter(String.class::isInstance)
                    .map(String.class::cast).filter(text -> TOKEN.matcher(text).matches()).findFirst()
                    : Optional.empty();
        } catch (IllegalArgumentException notJson) {
            return Optional.empty();
        }
    }

    /** Runs creates again. */
    @FunctionalInterface
    public interface Again {

        /** @param creates the creates @return how each ended @throws IOException if one couldn't be sent */
        Map<String, Next> run(List<Operation> creates) throws IOException;
    }
}
