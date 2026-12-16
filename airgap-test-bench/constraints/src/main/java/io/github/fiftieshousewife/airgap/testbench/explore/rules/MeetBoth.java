package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The rules that decide a field's keyword, as the strategy for conflicts says: where a value can meet every rule the
// stating sources hold (bounds, which the tightest meets, or closed sets that share a value), all of them, firmest
// first, combined as rules of equal rank are; else the firmest rank's, so a failure that refutes them gives way to
// the next source's
final class MeetBoth {

    private static final List<String> BOUNDS = Arrays.asList("minimum", "exclusiveMinimum", "minLength", "minItems",
            "maximum", "exclusiveMaximum", "maxLength", "maxItems");
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private MeetBoth() {
    }

    static List<Rule> deciding(final List<Rule> live) {
        final List<Rule> stating = live.stream()
                .filter(rule -> Conflicts.isStating(rule.getEvidence()))
                .sorted(Comparator.comparingInt(rule -> rule.getEvidence().rank()))
                .collect(Collectors.toList());
        return stating.size() > 1 && canMeetAll(stating) ? stating : firmest(live);
    }

    private static boolean canMeetAll(final List<Rule> rules) {
        final String keyword = rules.get(0).getKeyword();
        if ("enum".equals(keyword)) {
            return rules.get(0).getValues().stream()
                    .anyMatch(value -> rules.stream().allMatch(rule -> rule.getValues().contains(value)));
        }
        return BOUNDS.contains(keyword) && rules.stream().allMatch(MeetBoth::isBound);
    }

    private static boolean isBound(final Rule rule) {
        return rule.getValues().size() == 1 && NUMBER.matcher(rule.getValues().get(0)).matches();
    }

    private static List<Rule> firmest(final List<Rule> live) {
        final int best = live.stream().mapToInt(rule -> rule.getEvidence().rank()).min().orElse(Integer.MAX_VALUE);
        return live.stream().filter(rule -> rule.getEvidence().rank() == best).collect(Collectors.toList());
    }
}
