package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import lombok.Getter;

/**
 * A call the agent refused in a start, as its report names it: kind, target, the setting behind it, the caller and its
 * stack, innermost first.
 */
@Getter
public final class RefusedCall {

    private static final Pattern ENVIRONMENT_VARIABLE = Pattern.compile("[A-Z][A-Z0-9_]*");

    private final String kind;
    private final String target;
    private final String setting;
    private final String caller;
    private final List<String> stack;

    private RefusedCall(final Map<?, ?> line) {
        this.kind = Values.text(line, "kind", "");
        this.target = Values.text(line, "target", "");
        this.setting = Values.text(Values.map(line, "setting"), "name", null);
        this.caller = Values.text(line, "caller", "(unknown)");
        this.stack = Collections.unmodifiableList(Values.texts(line, "stack"));
    }

    /**
     * @param report the agent's report
     * @return each distinct refused kind and target once, with the first line that named it, in the summary's order
     *     (kind, then target), so the order threads ran in doesn't change what the loop does
     * @throws IOException if the report can't be read
     */
    public static List<RefusedCall> in(final File report) throws IOException {
        final Map<String, RefusedCall> calls = new TreeMap<>();
        lines(report).forEach(line -> add(calls, line));
        return new ArrayList<>(calls.values());
    }

    // Each whole line of the report, as a JSON object; none if there is no report
    static List<Map<?, ?>> lines(final File report) throws IOException {
        final List<Map<?, ?>> lines = new ArrayList<>();
        if (report.isFile()) {
            for (final String line : Files.readAllLines(report.toPath(), StandardCharsets.UTF_8)) {
                final Object parsed = parsed(line);
                if (parsed instanceof Map) {
                    lines.add((Map<?, ?>) parsed);
                }
            }
        }
        return lines;
    }

    // A line cut off when a start was stopped part-way through writing it is no call.
    private static Object parsed(final String line) {
        try {
            return JsonText.parse(line);
        } catch (IllegalArgumentException cutOff) {
            return null;
        }
    }

    private static void add(final Map<String, RefusedCall> calls, final Map<?, ?> line) {
        if ("refused".equals(line.get("outcome"))) {
            final RefusedCall call = new RefusedCall(line);
            calls.putIfAbsent(call.key(), call);
        }
    }

    /**
     * @param readyWithout whether the start was ready with it refused
     * @return the call, for the loop to choose a stand-in for when no system in the settings has its address
     */
    public CallToUnknownSystem toUnknownSystemCall(final boolean readyWithout) {
        return new CallToUnknownSystem(kind, target, stack, setting, readyWithout);
    }

    /** @return the kind and target, which say whether two calls are the same */
    public String key() {
        return kind + " " + target;
    }

    @Override
    public String toString() {
        return key() + " (from " + caller + ")";
    }

    /**
     * @return what the call says about why a stand-in written for it didn't take: the setting the report names is an
     *     environment variable, such as the one inside {@code ${POSTGRES_URL:...}}, which no settings file outranks
     */
    public String whyNotTaken() {
        return setting != null && ENVIRONMENT_VARIABLE.matcher(setting).matches()
                ? toString() + ": its setting, " + setting + ", is an environment variable, which outranks the local"
                        + " profile; name the property that reads it in the system's settings"
                : toString();
    }

    // Why each of the calls' stand-ins didn't take
    static List<String> whyEachNotTaken(final List<RefusedCall> calls) {
        final List<String> reasons = new ArrayList<>();
        calls.forEach(call -> reasons.add(call.whyNotTaken()));
        return reasons;
    }
}
