package io.github.fiftieshousewife.airgap.testbench.explore.creates.chosen;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.BodyTexts;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.FirstBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies.ChosenBodies;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.choose.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.web.RouteHandlers;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * The body a create's first request sends, chosen by the explorer's new core from the ways to each error site its
 * handler reaches, starting from the body the tries would send first. A create whose handler the routes file doesn't
 * hold, or whose bytecode can't be read, keeps that body, as the explorer did before the core; {@code NONE} chooses
 * none.
 */
public final class ChosenFirstBodies {

    public static final ChosenFirstBodies NONE = new ChosenFirstBodies(null, RouteHandlers.NONE);

    private final ChosenBodies bodies;
    private final RouteHandlers handlers;

    /**
     * @param bodies chooses a body for a handler, on the application's class path
     * @param handlers the method each route runs
     */
    public ChosenFirstBodies(final ChosenBodies bodies, final RouteHandlers handlers) {
        this.bodies = bodies;
        this.handlers = handlers;
    }

    /**
     * @param route the create's route, as the API document's operation names it
     * @param first the first try's body as the tries chose it
     * @return the same body, holding the values chosen, if the route's handler is known
     */
    public FirstBody into(final String route, final FirstBody first) {
        handlers.of(route).flatMap(handler -> chosen(handler, first.values())).map(Choice::getBody)
                .map(BodyTexts::texts).ifPresent(first::chose);
        return first;
    }

    // A method the handler calls that can't be read leaves the body the tries chose: the core is no worse than before
    private Optional<Choice> chosen(final String handler, final Map<String, String> first) {
        try {
            return bodies.of(handler, BodyTexts.nested(first), ChainRows.NONE);
        } catch (AnalyzerException unread) {
            return Optional.empty();
        }
    }
}
