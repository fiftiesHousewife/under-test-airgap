package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.PatternDates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.PlainValues;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.SentValue;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.ValueSource;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.SentDates;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

// What a failure's text changes in the body (see CreateTries): the values it gives (see GivenValues), each sentence's
// subject, the markers it quotes, the missing rows it names (see MissingIds), and the fields it names not sent
final class FailureChanges {

    private static final Set<State> TRIED = EnumSet.of(State.PLAIN, State.MARKER_AGAIN, State.FRESH, State.NUMBER);

    private final Map<String, Field> fields;
    private final SentBody sent;
    private final BiFunction<String, Lookup, Optional<Lookup>> referenced;
    private final Map<String, NotTaken> everNotTaken = new LinkedHashMap<>();
    private final GivenValues given;
    private Lookup needed;

    FailureChanges(final Map<String, Field> fields, final SentBody sent,
            final BiFunction<String, Lookup, Optional<Lookup>> referenced) {
        this.fields = fields;
        this.sent = sent;
        this.referenced = referenced;
        this.given = new GivenValues(fields, sent);
    }

    // The lookup a field the failure names needs a row for, if any, from the response and the request's exceptions
    Optional<Lookup> fromText(final TryOutcome outcome) {
        needed = null;
        final String text = FailureText.codesAsWords(outcome.getThrown() == null ? outcome.getText()
                : outcome.getText() + "\n" + FailureText.asProse(outcome.getThrown()));
        final Set<String> unoffered = offered(outcome, text);
        final Set<String> notTaken = FailureText.notTaken(text, unoffered);
        notTaken.forEach(field -> notTaken(field, text));
        final Set<String> quoted = ExampleOrOut.quoted(sent, text, outcome.getThrown());
        final Set<String> subjects = FailureText.subjects(text, unoffered, sent::sends);
        quoted.removeAll(sent.changed());
        subjects.removeAll(sent.changed());
        Arrays.asList(quoted, notTaken, ExampleOrOut.aboutQuotedMarkers(sent, text, fields.keySet()),
                PatternDates.patternFields(text, sent.values())).forEach(subjects::removeAll);
        quoted.forEach(field -> ExampleOrOut.of(sent, field, fields.get(field).getExample()));
        subjects.forEach(this::fromSubject);
        outcome.getMissing().forEach((name, type) -> missing(name, type, outcome.getDocumented()));
        FailureText.named(text, fields.keySet()).stream().filter(field -> !sent.sends(field)
                && !sent.changed().contains(field) && !notTaken.contains(field)).forEach(this::added);
        return Optional.ofNullable(needed);
    }

    // The values the create's rules offer (see GivenValues), then those the text gives; the fields offered none
    private Set<String> offered(final TryOutcome outcome, final String text) {
        final Set<String> offered = given.fromRules(outcome, FailureText.named(text, fields.keySet()));
        given.fromText(outcome);
        return fields.keySet().stream().filter(field -> !offered.contains(field))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    void notTaken(final String field, final String text) {
        everNotTaken.putIfAbsent(field, new NotTaken(field, sent.values().get(field), text));
        sent.moveTo(field, State.LEFT_OUT, null);
    }

    Collection<NotTaken> notTaken() {
        return everNotTaken.values();
    }

    // A field the try lacked, or the fields of the object it names, added; one the document lacks made, with an example
    private void missing(final String name, final String type, final Map<String, String> documented) {
        final List<String> inside = fields.keySet().stream().filter(field -> field.startsWith(name + "."))
                .collect(Collectors.toList());
        if (inside.isEmpty()) {
            fields.computeIfAbsent(name, made -> Field.builder().name(made).type(type)
                    .example(documented.getOrDefault(made, PlainValues.ofType(type))).build());
            inside.add(name);
        }
        inside.stream().filter(field -> !sent.sends(field) && !sent.changed().contains(field)).forEach(this::added);
    }

    // A field a sentence is about: added if not sent; its example if it holds its marker; a week later if it holds the
    // run's date, as a date or a text field's plain value; true or false flipped; else out. Ids and later dates stay
    private void fromSubject(final String field) {
        if (!sent.sends(field)) {
            added(field);
        } else if (sent.states().isIn(field, State.MARKER)) {
            ExampleOrOut.of(sent, field, fields.get(field).getExample());
        } else if (sent.states().isIn(field, State.RUN_DATE)
                || SentDates.isOn(sent.firstBody().runDate(), sent.values().get(field))) {
            SentDates.weekAfter(sent.firstBody().runDate(), sent.values().get(field))
                    .ifPresent(later -> sent.moveTo(field, State.LATER_DATE,
                            SentValue.of(later, ValueSource.LATER_DATE)));
        } else {
            flippedOrOut(field);
        }
    }

    // A field sent its example, flipped, or left out; one sent its last value tried, left out
    private void flippedOrOut(final String field) {
        final boolean example = sent.states().isIn(field, State.EXAMPLE) || sent.states().isIn(field, State.FLIPPED);
        if (example && !flipped(field) || TRIED.stream().anyMatch(state -> sent.states().isIn(field, state))) {
            sent.leaveOut(field);
        }
    }

    // Whether the field, true or false and not flipped before, was sent the other value
    private boolean flipped(final String field) {
        return "boolean".equals(fields.get(field).getType()) && sent.moveTo(field, State.FLIPPED,
                SentValue.of(String.valueOf(!Boolean.parseBoolean(sent.values().get(field))), ValueSource.FLIPPED));
    }

    // A required field not sent: a row for the lookup it was left out after; else its value when dropped, a marker only
    // after its example, as a marker may be the fault; else its marker. One not taken stays out, though required
    private void added(final String field) {
        if (everNotTaken.containsKey(field)) {
            return;
        }
        sent.states().require(field);
        final Optional<Lookup> lookup = sent.states().lookupLeftOutFor(field);
        if (lookup.isPresent()) {
            needed = referenced.apply(field, lookup.get()).orElse(null);
        } else if (!sentAgain(field)) {
            sent.markerAgain(field);
        }
    }

    private boolean sentAgain(final String field) {
        return !sent.held().wasKept(field) && sent.restored(field) || exampleAgain(field) || sent.restored(field);
    }

    private boolean exampleAgain(final String field) {
        final String example = ExampleOrOut.exampleFor(sent, field, fields.get(field).getExample());
        return example != null && sent.moveTo(field, State.EXAMPLE, SentValue.of(example, ValueSource.EXAMPLE));
    }
}
