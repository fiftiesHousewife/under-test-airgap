package io.github.fiftieshousewife.airgap.agent.settings;

/**
 * How the agent behaves in a run.
 *
 * <ul>
 * <li>{@code REFUSE}: refuse every risky call that isn't allowed, and report it. The default.</li>
 * <li>{@code REPORT}: let every risky call go ahead, and report it. For runs whose network is already blocked.</li>
 * <li>{@code LOG}: let every risky call go ahead, and report each one in detail, calls to the machine itself
 * included: the time, the thread, the whole stack and, for a program, its whole command. For runs against stand-ins
 * on the machine itself, never against production.</li>
 * <li>{@code OFF}: do nothing: no hooks, no report.</li>
 * </ul>
 */
public enum Mode {
    REFUSE,
    REPORT,
    LOG,
    OFF
}
