package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The calls the loop's settings keep refused: those to a system whose approach is keep-refused, such as a library's
// update check that the application works without. The loop neither stands in for them nor stops on them, and names
// each, once, when it ends.
final class KeptRefused {

    private final Map<String, RefusedCall> kept = new LinkedHashMap<>();

    // The calls not kept refused, in order; those that are, kept to be named
    List<RefusedCall> without(final List<RefusedCall> calls, final StandIns standIns) {
        final List<RefusedCall> others = new ArrayList<>();
        for (final RefusedCall call : calls) {
            final ExternalSystem system = standIns.find(call.getTarget());
            if (system != null && system.isKeptRefused()) {
                kept.putIfAbsent(call.key(), call);
            } else {
                others.add(call);
            }
        }
        return others;
    }

    // Each call kept refused, on a line of its own after a line saying so; empty if there were none
    String saying() {
        final StringBuilder text = new StringBuilder();
        if (!kept.isEmpty()) {
            text.append("\n  Kept refused, as the settings say:");
            kept.values().forEach(call -> text.append("\n  ").append(call));
        }
        return text.toString();
    }
}
