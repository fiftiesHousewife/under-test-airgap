package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureMessage;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.NotTaken;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// A create's line in explore-results.jsonl, and the words for how it ended
final class ResultLine {

    private static final Map<Next.Step, String> TEXTS = new EnumMap<>(Next.Step.class);

    static {
        TEXTS.put(Next.Step.MADE, "table");
        TEXTS.put(Next.Step.BLOCKED, "blocked_by");
        TEXTS.put(Next.Step.STOPPED, "failure");
        TEXTS.put(Next.Step.NEEDS_ROW, "table");
        TEXTS.put(Next.Step.SEND, "failure");
    }

    private ResultLine() {
    }

    static Map<String, Object> of(final String create, final Next end, final int tries) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("create", create);
        line.put("ended", ended(end));
        line.put("tries", tries);
        line.put(TEXTS.get(end.getStep()), text(end));
        if (!end.getNotTaken().isEmpty()) {
            line.put("not_taken", end.getNotTaken().stream().map(NotTaken::getField).collect(Collectors.toList()));
        }
        if (end.getRequiredOnly() != 0) {
            line.put("required_only", end.getRequiredOnly());
        }
        if (!end.getUnreadMandatory().isEmpty()) {
            line.put("unread_mandatory", end.getUnreadMandatory());
        }
        return line;
    }

    static String text(final Next end) {
        return end.getText() == null ? "" : FailureMessage.of(end.getText());
    }

    static String ended(final Next end) {
        return end.getStep().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
