package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Verdict;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

// Each conflict among the sources that state a field's rules (see Conflict): the database schema, the Java classes,
// the SQL and the code's comparisons, and the API document. A failure's message and a field's name are left out, as
// they show what happened, not what a source states. For each field and keyword, each pair of those sources whose
// values differ, the stricter first: the one its kind orders first (see Kind.ordered), else the firmer source's, with
// no value only the looser takes; and each field a firm source requires and the document, which
// states a rule on it, doesn't
final class Conflicts {

    private static final List<RuleSource> STATING = Arrays.asList(RuleSource.COMPARISON, RuleSource.SQL,
            RuleSource.DATABASE_SCHEMA, RuleSource.BYTECODE, RuleSource.API_DOCUMENT);

    private static final List<RuleSource> SEEN = Arrays.asList(RuleSource.COMPARISON, RuleSource.SQL);

    private Conflicts() {
    }

    static boolean isStating(final RuleSource evidence) {
        return STATING.contains(evidence);
    }

    // The conflict's resolution by the first success that settles it: which of its rules the value sent met
    static Resolution settled(final Conflict conflict, final List<RequestValues> successes) {
        return successes.stream()
                .map(success -> settledBy(conflict, success))
                .filter(resolution -> resolution != Resolution.OPEN)
                .findFirst()
                .orElse(Resolution.OPEN);
    }

    private static Resolution settledBy(final Conflict conflict, final RequestValues success) {
        final Verdict looser = MeetsAll.verdict(conflict.getLooser(), success);
        final Verdict stricter = MeetsAll.verdict(conflict.getStricter(), success);
        return looser == Verdict.UNKNOWN || stricter == Verdict.UNKNOWN ? Resolution.OPEN
                : resolution(stricter == Verdict.MEETS, looser == Verdict.MEETS);
    }

    private static Resolution resolution(final boolean stricter, final boolean looser) {
        if (stricter) {
            return looser ? Resolution.MET_BY_BOTH : Resolution.STRICTER_HELD;
        }
        return looser ? Resolution.LOOSER_HELD : Resolution.OPEN;
    }

    static List<Conflict> of(final Collection<Rule> rules) {
        final List<Rule> stated = rules.stream()
                .filter(rule -> STATING.contains(rule.getSource()) && rule.getOnlyWhen() == null)
                .collect(Collectors.toList());
        final List<Conflict> conflicts = new ArrayList<>();
        bySubject(stated).values().forEach(same -> pairs(same, conflicts));
        conflicts.addAll(Required.unheld(stated));
        return conflicts;
    }

    private static Map<List<String>, List<Rule>> bySubject(final List<Rule> rules) {
        final Map<List<String>, List<Rule>> grouped = new LinkedHashMap<>();
        rules.stream()
                .filter(rule -> rule.behaviour().isComparedAcrossSources())
                .forEach(rule -> grouped
                        .computeIfAbsent(Arrays.asList(rule.getFieldPath().getText(), rule.getKeyword()),
                                ignored -> new ArrayList<>())
                        .add(rule));
        return grouped;
    }

    // Closed sets the SQL or the code's comparisons show hold only the values seen so far, so one sharing a value with
    // the other set is part of it, not a disagreement
    private static boolean partOfTheSameSet(final Rule one, final Rule other) {
        final boolean seen = SEEN.contains(one.getSource()) || SEEN.contains(other.getSource());
        return seen && one.behaviour().isSeenInParts() && one.behaviour().canMeetAll(Arrays.asList(one, other));
    }

    private static void pairs(final List<Rule> same, final List<Conflict> conflicts) {
        for (int first = 0; first < same.size(); first++) {
            final Rule one = same.get(first);
            same.subList(first + 1, same.size()).stream()
                    .filter(other -> !Objects.equals(one.getValues(), other.getValues()))
                    .filter(other -> !partOfTheSameSet(one, other))
                    .forEach(other -> conflicts.add(stricterFirst(one, other)));
        }
    }

    private static Conflict stricterFirst(final Rule one, final Rule other) {
        return one.behaviour().order(one, other)
                .map(order -> conflict(order.getStricter(), order.getLooser(), order.getOnlyLooserTakes()))
                .orElseGet(() -> other.getSource().firmness() < one.getSource().firmness() ? conflict(other, one,
                        null)
                        : conflict(one, other, null));
    }

    private static Conflict conflict(final Rule stricter, final Rule looser, final String value) {
        return Conflict.builder()
                .path(stricter.getFieldPath())
                .keyword(stricter.getKeyword())
                .stricter(stricter)
                .looser(looser)
                .onlyLooserTakes(value)
                .build();
    }
}
