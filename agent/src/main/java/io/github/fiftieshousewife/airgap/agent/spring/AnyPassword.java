package io.github.fiftieshousewife.airgap.agent.spring;

/**
 * Whether Spring Security's password check is skipped, so a login with any password succeeds for a user the
 * application holds: given as the agent's setting {@code passwords=any}, for the local-start loop's explorer and the
 * tests written from what it found, which a password the explorer changed would otherwise lock out. The user, their
 * roles and whether their account is locked or disabled are still the application's to check. Loaded by the
 * bootstrap class loader, so the advice copied into Spring Security reads the same flag.
 */
public final class AnyPassword {

    private static volatile boolean on;

    private AnyPassword() {
    }

    /** @param any whether any password is accepted, from the agent's settings */
    public static void open(final boolean any) {
        on = any;
    }

    /** @return whether the password check is skipped */
    public static boolean isOn() {
        return on;
    }
}
