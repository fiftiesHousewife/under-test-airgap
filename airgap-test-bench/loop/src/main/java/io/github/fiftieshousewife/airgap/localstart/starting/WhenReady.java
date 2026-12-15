package io.github.fiftieshousewife.airgap.localstart.starting;

/**
 * What the loop does once a start is ready: the project's exercise then the explorer, as each start of the loop does;
 * the application kept running for a person's or a tool's requests (see {@link KeptRunning}); or only the API
 * document's creates run, to measure them, and the application then kept running, for replaying their tries.
 */
public enum WhenReady {
    EXERCISED, KEPT_RUNNING, CREATES_THEN_KEPT_RUNNING;

    /**
     * @param keptRunning whether a person asked for the application to be kept running
     * @param createsOnly whether a person asked for only the creates to be run
     * @return what the loop does
     */
    public static WhenReady of(final boolean keptRunning, final boolean createsOnly) {
        if (createsOnly) {
            return CREATES_THEN_KEPT_RUNNING;
        }
        return keptRunning ? KEPT_RUNNING : EXERCISED;
    }

    /** @return whether the application is kept running once ready, so the loop builds nothing from the start */
    public boolean isKeptRunning() {
        return this != EXERCISED;
    }

    /** @return whether the explorer runs only the creates */
    public boolean isCreatesOnly() {
        return this == CREATES_THEN_KEPT_RUNNING;
    }
}
