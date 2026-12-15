package io.github.fiftieshousewife.airgap.testbench.choosing;

import io.github.fiftieshousewife.airgap.testbench.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// A part of the rule's when that it leaves out matches any call; a host is a pattern where * stands for any characters.
final class ChoosingRule {

    private static final List<String> KEYS = Arrays.asList("when", "choose", "why");
    private static final List<String> WHEN = Arrays.asList("kinds", "ports", "host", "stack", "setting",
            "ready_without");
    private static final List<String> CHOOSE = Arrays.asList("approach", "jdbc", "scheme", "port", "schema", "kind");
    private static final Map<String, String> ID_PREFIXES = new HashMap<>();
    private static final Pattern NOT_IN_AN_ID = Pattern.compile("[^a-z0-9._-]");

    static {
        ID_PREFIXES.put("h2-in-dialect", "db-");
        ID_PREFIXES.put("recorded-responses", "service-");
        ID_PREFIXES.put("keep-refused", "kept-");
        ID_PREFIXES.put("mail-server", "mail-");
    }

    private final Map<?, ?> when;
    private final Map<?, ?> choose;
    private final String why;
    private final Pattern host;

    private ChoosingRule(final Map<?, ?> rule) {
        Values.onlyKnown(rule, KEYS, "a choosing rule");
        this.when = Values.map(rule, "when");
        this.choose = Values.map(rule, "choose");
        Values.onlyKnown(when, WHEN, "a choosing rule's when");
        Values.onlyKnown(choose, CHOOSE, "a choosing rule's choose");
        this.why = Values.text(rule, "why", "a rule");
        final String hostPattern = Values.text(when, "host", null);
        this.host = hostPattern == null ? null
                : Pattern.compile(Pattern.quote(hostPattern.toLowerCase(Locale.ROOT)).replace("*", "\\E.*\\Q"));
    }

    static ChoosingRule of(final Object rule) {
        return new ChoosingRule(Values.object(rule, "a choosing rule"));
    }

    boolean matches(final CallToUnknownSystem call) {
        return isOfKindAndPort(call) && isOfHostAndStack(call) && isOfSettingAndReadiness(call);
    }

    private boolean isOfKindAndPort(final CallToUnknownSystem call) {
        final List<String> kinds = Values.texts(when, "kinds");
        final List<Integer> ports = Values.numbers(when, "ports");
        return (kinds.isEmpty() || kinds.contains(call.getKind()))
                && (ports.isEmpty() || ports.contains(portOf(call.getTarget())));
    }

    private boolean isOfHostAndStack(final CallToUnknownSystem call) {
        final List<String> frames = Values.texts(when, "stack");
        return (host == null || host.matcher(hostOf(call.getTarget())).matches())
                && (frames.isEmpty() || call.getStack().stream().anyMatch(frame -> frames.stream()
                        .anyMatch(frame::startsWith)));
    }

    private boolean isOfSettingAndReadiness(final CallToUnknownSystem call) {
        return (!Boolean.TRUE.equals(when.get("setting")) || call.getSetting() != null)
                && (!Boolean.TRUE.equals(when.get("ready_without")) || call.isReadyWithout());
    }

    ExternalSystem systemFor(final CallToUnknownSystem call) {
        final String approach = Values.text(choose, "approach", "");
        final String id = ID_PREFIXES.getOrDefault(approach, "system-")
                + NOT_IN_AN_ID.matcher(hostOf(call.getTarget())).replaceAll("-");
        return ExternalSystem.builder().id(id).addresses(addressesFor(call)).approach(approach)
                .schema(Values.text(choose, "schema", null)).kind(Values.text(choose, "kind", null))
                .chosenBy("loop: " + why).build();
    }

    private List<String> addressesFor(final CallToUnknownSystem call) {
        final String hostAndPort = hostOf(call.getTarget()) + ":" + portFor(call);
        final String jdbc = Values.text(choose, "jdbc", null);
        if (jdbc != null) {
            return Arrays.asList(hostAndPort, jdbc + hostAndPort + "/");
        }
        final String scheme = Values.text(choose, "scheme", null);
        return Collections.singletonList(scheme == null ? call.getTarget() : scheme + "://" + hostAndPort);
    }

    private int portFor(final CallToUnknownSystem call) {
        final int given = portOf(call.getTarget());
        return given > 0 ? given : Values.number(choose, "port", 0);
    }

    static String hostOf(final String target) {
        final int colon = target.lastIndexOf(':');
        return (colon < 0 ? target : target.substring(0, colon)).toLowerCase(Locale.ROOT);
    }

    static int portOf(final String target) {
        final int colon = target.lastIndexOf(':');
        try {
            return colon < 0 ? -1 : Integer.parseInt(target.substring(colon + 1));
        } catch (NumberFormatException notAPort) {
            return -1;
        }
    }
}
