package io.github.fiftieshousewife.airgap.localstart;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.Addresses;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.settings.SettingNames;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What stands in for each refused call: the settings to write, from the system the call reached; or why the loop has
 * to stop and ask a person. The system's own settings come first, since the report names the innermost setting,
 * which may be the environment variable inside a placeholder that no settings file can override. Configuration
 * fetched while Spring starts is turned off by its own setting instead.
 */
public final class StandIns {

    private final List<ExternalSystem> systems;
    private final StandInValues values;
    private final StandInServers servers;
    private final DatabaseServers databases;
    private final Set<String> standingIn = new HashSet<>();

    /** @param settings the loop's settings: its systems, and the value each approach gives each kind */
    public StandIns(final LocalStartSettings settings) {
        this(settings, StandInServers.none());
    }

    /**
     * @param settings the loop's settings: its systems, and the value each approach gives each kind
     * @param servers the stand-in servers started for systems that need one
     */
    public StandIns(final LocalStartSettings settings, final StandInServers servers) {
        this(settings, servers, DatabaseServers.none());
    }

    /**
     * @param settings the loop's settings: its systems, and the value each approach gives each kind
     * @param servers the stand-in servers started for systems that need one
     * @param databases the database servers started for systems that need one
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The loop's own servers, which it stands in with")
    public StandIns(final LocalStartSettings settings, final StandInServers servers, final DatabaseServers databases) {
        this.servers = servers;
        this.databases = databases;
        this.systems = new ArrayList<>(settings.getSystems());
        this.systems.sort(Comparator.comparing(ExternalSystem::getId));
        this.values = new StandInValues(settings.getApproachValues(), this::serverAddress);
    }

    // The address of the system's stand-in server, or else of its database server, or null for neither
    private String serverAddress(final String system) {
        final String served = servers.address(system);
        return served != null ? served : databases.address(system);
    }

    /** @return each request a stand-in server had no recorded answer for, as "system: METHOD path" */
    public List<String> unanswered() {
        return servers.unanswered();
    }

    /**
     * @param call a call a start refused
     * @return the settings that stand in for what it reached, or why the loop must stop
     */
    public Decision decide(final RefusedCall call) {
        final String fetcher = SettingNames.offSwitch(call.getSetting());
        if (fetcher != null) {
            return Decision.write(Collections.singletonMap(fetcher, new StandIn("false",
                    "configuration fetched while Spring starts")));
        }
        if ("process".equals(call.getKind())) {
            return Decision.stop("a program can't be stood in for: turn off what starts it (Spring Boot's Docker"
                    + " Compose support: --spring.docker.compose.enabled=false), or allow it in testing/airgap.yaml if"
                    + " it is safe");
        }
        final ExternalSystem system = find(call.getTarget());
        if (system == null) {
            return Decision.stop("no system in the list has this address: add one and choose its stand-in");
        }
        if (!system.isChosen()) {
            return Decision.stop("the stand-in for system '" + system.getId() + "' is not chosen");
        }
        return forSystem(system, call);
    }

    private Decision forSystem(final ExternalSystem system, final RefusedCall call) {
        final List<String> names = system.getSettings().isEmpty() && call.getSetting() != null
                ? Collections.singletonList(call.getSetting()) : system.getSettings();
        if (names.isEmpty()) {
            return Decision.stop("the report names no setting: the address is built in code, so it needs a stand-in"
                    + " bean");
        }
        final String value = values.valueFor(system, call.getKind());
        if (value == null) {
            return Decision.stop("no value for approach '" + system.getApproach() + "' and kind '"
                    + call.getKind() + "'");
        }
        return Decision.write(settingsFor(system, names, value));
    }

    /**
     * @return the stand-ins for every system with a chosen approach and settings, before any start; a system H2 stands
     *     in for in its dialect is stood in for with no setting, by the agent's redirects
     */
    public Map<String, StandIn> firstPass() {
        final Map<String, StandIn> written = new LinkedHashMap<>();
        systems.forEach(system -> written.putAll(firstPassOf(system)));
        return written;
    }

    private Map<String, StandIn> firstPassOf(final ExternalSystem system) {
        final String value = values.firstPassValue(system);
        final boolean bySettings = value != null;
        if (bySettings || DialectStandIns.APPROACH.equals(system.getApproach())) {
            standingIn.add(system.getId());
        }
        return bySettings ? settingsFor(system, system.getSettings(), value) : Collections.emptyMap();
    }

    /**
     * @param call a call a start refused
     * @return whether the first pass already stood in for the system it reached, so its stand-in didn't take
     */
    public boolean isStoodInFor(final RefusedCall call) {
        final ExternalSystem system = find(call.getTarget());
        return system != null && standingIn.contains(system.getId());
    }

    private Map<String, StandIn> settingsFor(final ExternalSystem system, final List<String> names,
            final String value) {
        final String why = "stands in for system " + system.getId();
        final Map<String, String> settings = databases.loginSettings(system.getId(), names);
        settings.putAll(StandInValues.settingsFor(system, names, value));
        final Map<String, StandIn> written = new LinkedHashMap<>();
        settings.forEach((name, set) -> written.put(name, new StandIn(set, why)));
        return written;
    }

    ExternalSystem find(final String target) {
        return systems.stream().filter(system -> system.getAddresses().stream()
                .anyMatch(address -> Addresses.match(target, address))).findFirst().orElse(null);
    }
}
