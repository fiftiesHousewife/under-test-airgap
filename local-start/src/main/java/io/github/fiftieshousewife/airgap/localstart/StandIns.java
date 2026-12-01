package io.github.fiftieshousewife.airgap.localstart;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What stands in for each refused call: the settings to write, from the system the call reached; or why the loop has
 * to stop and ask a person. The system's own settings come first, since the report names the innermost setting,
 * which may be the environment variable inside a placeholder that no settings file can override. Configuration
 * fetched while Spring starts is turned off by its own setting instead.
 */
public final class StandIns {

    private static final String[][] START_UP_FETCHERS = {
        {"spring.cloud.config.", "spring.cloud.config.enabled"}, {"spring.cloud.vault.", "spring.cloud.vault.enabled"},
        {"spring.cloud.consul.", "spring.cloud.consul.enabled"}, {"eureka.client.", "eureka.client.enabled"}};

    private final List<ExternalSystem> systems;
    private final StandInValues values;
    private final StandInServers servers;
    private final java.util.Set<String> standingIn = new java.util.HashSet<>();

    /** @param settings the loop's settings: its systems, and the value each approach gives each kind */
    public StandIns(final LocalStartSettings settings) {
        this(settings, StandInServers.none());
    }

    /**
     * @param settings the loop's settings: its systems, and the value each approach gives each kind
     * @param servers the stand-in servers started for systems that need one
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The loop's own servers, which it stands in with")
    public StandIns(final LocalStartSettings settings, final StandInServers servers) {
        this.systems = new java.util.ArrayList<>(settings.getSystems());
        this.values = new StandInValues(settings.getApproachValues(), servers);
        this.servers = servers;
        this.systems.sort(Comparator.comparing(ExternalSystem::getId));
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
        final String fetcher = startUpFetcherOff(call.getSetting());
        if (fetcher != null) {
            return Decision.write(singleton(fetcher, "false", "configuration fetched while Spring starts"));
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
                ? java.util.Collections.singletonList(call.getSetting()) : system.getSettings();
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

    /** @return the stand-ins for every system with a chosen approach and settings, before any start */
    public Map<String, StandIn> firstPass() {
        final Map<String, StandIn> written = new LinkedHashMap<>();
        for (final ExternalSystem system : systems) {
            final String value = system.isChosen() ? values.valueFor(system, "") : null;
            if (value != null && !system.getSettings().isEmpty()) {
                written.putAll(settingsFor(system, system.getSettings(), value));
                standingIn.add(system.getId());
            }
        }
        return written;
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
        final Map<String, StandIn> written = new LinkedHashMap<>();
        StandInValues.settingsFor(system, names, value)
                .forEach((name, set) -> written.put(name, new StandIn(set, why)));
        return written;
    }

    private ExternalSystem find(final String target) {
        for (final ExternalSystem system : systems) {
            for (final String address : system.getAddresses()) {
                if (Addresses.match(target, address)) {
                    return system;
                }
            }
        }
        return null;
    }

    private static String startUpFetcherOff(final String setting) {
        for (final String[] fetcher : START_UP_FETCHERS) {
            if (setting != null && setting.startsWith(fetcher[0])) {
                return fetcher[1];
            }
        }
        return null;
    }

    private static Map<String, StandIn> singleton(final String name, final String value, final String why) {
        final Map<String, StandIn> written = new LinkedHashMap<>();
        written.put(name, new StandIn(value, why));
        return written;
    }
}
