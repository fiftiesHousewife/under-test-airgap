package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.PatternDates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

// What a failure's text changes in the body (see CreateTries): the values it gives (see GivenValues), each sentence's
// subject, the markers it quotes, the missing rows it names (see MissingIds), and the fields it names not sent
final class FailureChanges {

    private static final Set<State> TRIED = EnumSet.of(State.PLAIN, State.MARKER_AGAIN, State.FRESH);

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
        given.fromText(outcome.getText());
        final String text = FailureText.codesAsWords(outcome.getThrown() == null ? outcome.getText()
                : outcome.getText() + "\n" + FailureText.asProse(outcome.getThrown()));
        final Set<String> notTaken = FailureText.notTaken(text, fields.keySet());
        notTaken.forEach(field -> notTaken(field, text));
        final Set<String> quoted = ExampleOrOut.quoted(sent, text, outcome.getThrown());
        final Set<String> subjects = FailureText.subjects(text, fields.keySet(), sent::sends);
        quoted.removeAll(sent.changed());
        subjects.removeAll(sent.changed());
        Arrays.asList(quoted, notTaken, ExampleOrOut.aboutQuotedMarkers(sent, text, fields.keySet()),
                PatternDates.patternFields(text, sent.values())).forEach(subjects::removeAll);
        quoted.forEach(field -> ExampleOrOut.of(sent, field, fields.get(field).getExample()));
        subjects.forEach(this::fromSubject);
        fromCode(outcome);
        FailureText.named(text, fields.keySet()).stream().filter(field -> !sent.sends(field)
                && !sent.changed().contains(field) && !notTaken.contains(field)).forEach(this::added);
        return Optional.ofNullable(needed);
    }

    private void notTaken(final String field, final String text) {
        everNotTaken.putIfAbsent(field, new NotTaken(field, sent.values().get(field), text));
        sent.moveTo(field, State.LEFT_OUT, null);
    }

    Collection<NotTaken> notTaken() {
        return everNotTaken.values();
    }

    // A field the try lacked: added, if not sent, or the fields of an object the document gives them for; one the
    // document lacks made a field, its example the one the document gives its name elsewhere, else a plain value
    private void missing(final String name, final String type, final Map<String, String> documented) {
        final List<String> inside = fields.keySet().stream().filter(field -> field.startsWith(name + "."))
                .collect(Collectors.toList());
        if (inside.isEmpty()) {
            fields.computeIfAbsent(name, made -> Field.builder().name(made).type(type)
                    .example(documented.getOrDefault(made, FirstBody.plainOfType(type))).build());
            inside.add(name);
        }
        inside.stream().filter(field -> !sent.sends(field) && !sent.changed().contains(field)).forEach(this::added);
    }

    // What the code showed: each field the try lacked, added; each text field the code takes some values of, the first
    private void fromCode(final TryOutcome outcome) {
        outcome.getMissing().forEach((name, type) -> missing(name, type, outcome.getDocumented()));
        TakenValues.offers(fields, sent.values(), outcome.getCodeValues()).forEach(given::offered);
    }

    // A field a sentence is about: added if not sent; its example if it holds its marker; a week later if it holds the
    // run's date; the other value if true or false; else left out. A row's id, or a date made later, is kept
    private void fromSubject(final String field) {
        if (!sent.sends(field)) {
            added(field);
        } else if (sent.states().isIn(field, State.MARKER)) {
            ExampleOrOut.of(sent, field, fields.get(field).getExample());
        } else if (holdsRunDate(field)) {
            sent.firstBody().later(sent.values().get(field))
                    .ifPresent(later -> sent.moveTo(field, State.LATER_DATE, later));
        } else {
            flippedOrOut(field);
        }
    }

    // Sent the run's date, as a date in the first body, or as the plain value of a text field with no example
    private boolean holdsRunDate(final String field) {
        return sent.states().isIn(field, State.RUN_DATE) || sent.firstBody().isRunDate(sent.values().get(field));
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
        final String value = sent.values().get(field);
        return "boolean".equals(fields.get(field).getType()) && sent.moveTo(field, State.FLIPPED,
                String.valueOf(!Boolean.parseBoolean(value)));
    }

    // A required field not sent: a row for the lookup it was left out after; else its value when dropped, a marker
    // only after its example, even one another field gives, as a marker may be the fault; else its marker. One said
    // not taken stays out: another field sent makes it required, and the fallback to the required fields takes that out
    private void added(final String field) {
        if (!everNotTaken.containsKey(field)) {
            required(field);
        }
    }

    private void required(final String field) {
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
        final String example = fields.get(field).getExample();
        return example != null && sent.moveTo(field, State.EXAMPLE, example);
    }
}
