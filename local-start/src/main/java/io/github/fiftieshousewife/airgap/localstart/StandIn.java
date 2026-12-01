package io.github.fiftieshousewife.airgap.localstart;

import java.util.Locale;
import lombok.Value;

/**
 * A setting the loop writes into the local profile, with why: the system it stands in for. A setting whose name holds
 * {@code password} is shown in the build's log as {@link #HIDDEN}.
 */
@Value
public class StandIn {

    public static final String HIDDEN = "(hidden)";

    String value;
    String why;

    /**
     * @param name the setting's name
     * @return its value as the build's log shows it: {@link #HIDDEN} for a password
     */
    public String shownAs(final String name) {
        return name.toLowerCase(Locale.ROOT).contains("password") ? HIDDEN : value;
    }
}
