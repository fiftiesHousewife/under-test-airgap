package io.github.fiftieshousewife.airgap.agent;

/**
 * Marks the agent's own work on a thread, which no hook checks: reading the stack, git's index or a settings file
 * makes calls of its own. Each part of the agent takes the one instance once, from {@link Gate#ownWork()}, which
 * hands it only to the agent's own code, so application and test code can't mark their calls as the agent's. Own work
 * nests: the end of work started within more leaves the outer work unchecked.
 */
public final class OwnWork {

    OwnWork() {
    }

    /** The agent starts its own work on this thread, which no hook checks until {@link #ends}. */
    public void starts() {
        Gate.decidingStarts();
    }

    /** The agent's own work on this thread has ended. */
    public void ends() {
        Gate.decidingEnds();
    }
}
