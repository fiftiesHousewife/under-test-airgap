package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.OfferedValues;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The value to send each field whose value the create's model doesn't take, or which it left out though the model
// holds values to choose from for it: the value meeting every rule (see BodyValues), its example where that meets
// them and wasn't sent it before; while the failure names fields that can change, only to those and to any whose
// value breaks a rule. A field holding one of the code's values the failure names is sent those after it,
// as a value the code takes may still fail, as a delivery method with no provider set up does
final class TakenValues {

    private static final List<String> QUOTE_MARKS = Arrays.asList("'", "\"", "`");

    private final Map<String, Field> fields;
    private final BodyValues rules;

    TakenValues(final Map<String, Field> fields, final BodyValues rules) {
        this.fields = fields;
        this.rules = rules;
    }

    Map<String, String> offers(final Map<String, String> sent, final TryOutcome outcome) {
        final Map<String, String> offers = new LinkedHashMap<>();
        fields.keySet().forEach(name -> offer(name, sent).ifPresent(value -> offers.put(name, value)));
        final Set<String> named = namedSent(fields, sent, outcome);
        final Set<String> valued = new LinkedHashSet<>(offers.keySet());
        valued.addAll(OfferedValues.of(textOf(outcome), sent).keySet());
        if (canChange(named, sent, valued)) {
            offers.keySet().removeIf(name -> !named.contains(name) && !breaksARule(name, sent));
        }
        return offers;
    }

    // Whether the field holds a value an effective rule of the model refuses: it is sent another whatever the failure
    // names, as the value would fail again
    private boolean breaksARule(final String name, final Map<String, String> sent) {
        final String value = sent.get(name);
        return value != null && !rules.meets(name, value, sent);
    }

    // A value for the field if its value breaks a rule, or the model holds values to choose from for it that it
    // doesn't hold, or the code shows values it knows for it that it doesn't hold, as a value the code compared it
    // with is one
    private Optional<String> offer(final String name, final Map<String, String> sent) {
        final String value = sent.get(name);
        final boolean taken = value == null ? !rules.hasCandidates(name, sent) : isTaken(name, value, sent);
        if (taken) {
            return Optional.empty();
        }
        return rules.chosen(name, proposed(name, value, sent), sent).filter(chosen -> !chosen.equals(value));
    }

    // Whether the value held meets every rule, is among the values to choose from where there are any, and among
    // those the code knows where it shows any
    private boolean isTaken(final String name, final String value, final Map<String, String> sent) {
        return rules.meets(name, value, sent)
                && (!rules.hasCandidates(name, sent) || rules.isCandidate(name, value, sent))
                && rules.isKnownByTheCode(name, value, sent);
    }

    // The field's example where it holds one not sent before that the model takes, as the document's example is
    // evidence too; else, where the model holds values to choose from, none, so the first of them is chosen; else its
    // value
    private String proposed(final String name, final String value, final Map<String, String> sent) {
        if (hasFreshExample(name, value, sent)) {
            return fields.get(name).getExample();
        }
        return rules.hasCandidates(name, sent) ? null : value;
    }

    // Whether the field has an example it wasn't sent, among the values the model holds for it where it holds any. A
    // field left out may be sent its example again, as it was left out for being optional, not for its value
    private boolean hasFreshExample(final String name, final String value, final Map<String, String> sent) {
        final String example = fields.get(name).getExample();
        if (example == null || example.equals(value) || sentBefore(name, value, example)) {
            return false;
        }
        return !rules.hasCandidates(name, sent) || rules.isCandidate(name, example, sent);
    }

    private boolean sentBefore(final String name, final String value, final String example) {
        return value != null && rules.wasSent(name, example);
    }

    // The fields the try sent that the failure, with the exception thrown, names: while one of them can still
    // change, being optional or offered values by the code or the text, the code's values go only to them, as
    // the failure is about them. "Fixed Length is only allowed with the advanced strategy" names fixedLength, so
    // an optional fixedLength is left out first, and the strategy the code compares with the advanced one keeps
    // its value, as the rule may hold only while it is sent
    private static Set<String> namedSent(final Map<String, Field> fields, final Map<String, String> sent,
            final TryOutcome outcome) {
        final String text = textOf(outcome);
        final Set<String> named = FailureText.named(FailureText.codesAsWords(outcome.getThrown() == null ? text
                : text + "\n" + FailureText.asProse(outcome.getThrown())), fields.keySet());
        named.retainAll(sent.keySet());
        return named;
    }

    // Whether a field the failure names can still change: left out, being optional, or offered values by the code or
    // the text
    private boolean canChange(final Set<String> named, final Map<String, String> sent, final Set<String> valued) {
        return named.stream()
                .anyMatch(name -> valued.contains(name)
                        || !rules.effectiveRule(name, RuleKind.REQUIRED, sent).isPresent());
    }

    private static String textOf(final TryOutcome outcome) {
        return outcome.getText() == null ? "" : outcome.getText();
    }

    // Each field holding a value the model takes, among values to choose from, the next of them not yet sent; none
    // once each was sent. None when the failure quotes a value another field was sent, as "Invalid type 'x7k2'" does,
    // as it is about that field
    Map<String, String> after(final Map<String, String> sent, final TryOutcome outcome) {
        final Map<String, String> after = new LinkedHashMap<>();
        sent.forEach((name, value) -> {
            if (holdsATakenValue(name, value, sent)) {
                rules.chosen(name, null, sent).ifPresent(next -> after.put(name, next));
            }
        });
        final String text = textOf(outcome);
        if (sent.entrySet().stream().anyMatch(each -> !after.containsKey(each.getKey())
                && quotes(text, each.getValue()))) {
            after.clear();
        }
        return after;
    }

    private boolean holdsATakenValue(final String name, final String value, final Map<String, String> sent) {
        return fields.containsKey(name) && value != null && rules.hasCandidates(name, sent)
                && rules.meets(name, value, sent);
    }

    private static boolean quotes(final String text, final String value) {
        return value != null && !value.isEmpty() && QUOTE_MARKS.stream()
                .anyMatch(mark -> text.contains(mark + value + mark));
    }
}
