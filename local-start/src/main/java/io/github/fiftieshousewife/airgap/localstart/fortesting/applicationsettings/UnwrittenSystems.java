package io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings;

import io.github.fiftieshousewife.airgap.localstart.servers.mail.MailServers;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.Arrays;
import java.util.List;

/**
 * Why a component written for testing can't stand in for a system yet: one kept refused; an approach other than a
 * database H2 stands in for or a mail stand-in; a mail stand-in a setting points at, which needs a port chosen for the
 * run; a database no setting holds the address of, which needs a stand-in bean. IN_PROCESS is the approach of a
 * database H2 stands in for inside the application.
 */
public final class UnwrittenSystems {

    public static final String IN_PROCESS = "in-process-server";
    private static final List<String> WRITTEN = Arrays.asList(IN_PROCESS, "h2-in-dialect", MailServers.APPROACH);

    private UnwrittenSystems() {
    }

    /**
     * @param names the names of the application's settings that hold its address
     * @return a console row saying why the component can't stand in for it, or null if it can
     */
    public static String why(final ExternalSystem system, final List<String> names) {
        if (system.isKeptRefused()) {
            return "[!] " + system.getId() + " is kept refused: run the component under the agent, or its calls go"
                    + " through";
        }
        if (!WRITTEN.contains(system.getApproach())) {
            return "[-] " + system.getId() + ": " + system.getApproach() + " isn't written into the component yet";
        }
        return MailServers.APPROACH.equals(system.getApproach()) ? whyNotMail(system) : whyNotDatabase(system, names);
    }

    private static String whyNotMail(final ExternalSystem system) {
        return MailServers.ownAddress(system) == null ? "[-] " + system.getId() + ": a mail stand-in a setting points"
                + " at isn't written into the component yet" : null;
    }

    private static String whyNotDatabase(final ExternalSystem system, final List<String> names) {
        return names.isEmpty() ? "[-] " + system.getId() + ": no setting holds its address, so it needs a stand-in bean"
                : null;
    }
}
