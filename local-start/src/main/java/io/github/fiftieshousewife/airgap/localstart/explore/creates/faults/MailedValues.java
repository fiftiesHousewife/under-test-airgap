package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

// The values the application's code takes for each name, with first the values links in the mail it sent gave a
// parameter of that name, newest first, read from the mail stand-in's log at each try: a code the application made
// and mailed, held only in its memory, is found nowhere else. A field the code compares with a value it holds is
// offered first the codes in the newest message's text (see MailedWords)
final class MailedValues implements BiFunction<Fault, Set<String>, Map<String, List<String>>> {

    private final BiFunction<Fault, Set<String>, Map<String, List<String>>> code;
    private final BiFunction<Fault, Set<String>, Set<String>> held;
    private final File log;

    MailedValues(final BiFunction<Fault, Set<String>, Map<String, List<String>>> code,
            final BiFunction<Fault, Set<String>, Set<String>> held, final File log) {
        this.code = code;
        this.held = held;
        this.log = log;
    }

    @Override
    public Map<String, List<String>> apply(final Fault fault, final Set<String> names) {
        final Map<String, List<String>> values = new LinkedHashMap<>(code.apply(fault, names));
        final List<String> messages = messages();
        final Map<String, List<String>> mailed = new LinkedHashMap<>();
        messages.forEach(message -> MailedLinks.of(message).forEach((name, given) -> mailed.computeIfAbsent(name,
                ignored -> new ArrayList<>()).addAll(given)));
        if (!messages.isEmpty()) {
            held.apply(fault, names).forEach(name -> mailed.computeIfAbsent(name, ignored -> new ArrayList<>())
                    .addAll(0, MailedWords.codesIn(messages.get(0))));
        }
        mailed.forEach((name, given) -> {
            if (names.contains(name)) {
                final Set<String> both = new LinkedHashSet<>(given);
                both.addAll(values.getOrDefault(name, new ArrayList<>()));
                values.put(name, new ArrayList<>(both));
            }
        });
        return values;
    }

    // The log's messages, newest first; none while the log can't be read
    private List<String> messages() {
        final List<String> messages = new ArrayList<>();
        try {
            final String[] lines = TextFiles.readOr(log, "").split("\n");
            for (int at = lines.length - 1; at >= 0; at--) {
                if (!lines[at].trim().isEmpty()) {
                    messages.add(Values.text(Values.object(JsonText.parse(lines[at]), log.getName()), "message", ""));
                }
            }
        } catch (IOException | IllegalArgumentException unread) {
            return messages;
        }
        return messages;
    }
}
