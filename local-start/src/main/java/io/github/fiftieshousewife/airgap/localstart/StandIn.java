package io.github.fiftieshousewife.airgap.localstart;

import java.util.Locale;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Value;

/**
 * A setting the loop writes into the local profile, with why: the system it stands in for. A setting whose name holds
 * {@code password} is shown in the build's log as {@link #HIDDEN}.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class StandIn {

    public static final String HIDDEN = "(hidden)";

    String value;
    @Getter(AccessLevel.PACKAGE) String why;

    // Takes name, the setting's name. Returns its value as the build's log shows it: HIDDEN for a password.
    String shownAs(final String name) {
        return name.toLowerCase(Locale.ROOT).contains("password") ? HIDDEN : value;
    }
}
