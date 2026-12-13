package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.MissingIds;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.localstart.openapi.OfferedValues;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

// What a failure's text changes in the body (see CreateTries): the values it offers, each sentence's subject, the
// markers it quotes and the missing rows it names (see MissingIds), and the fields it names that weren't sent
final class FailureChanges {

    private static final Set<State> TRIED = EnumSet.of(State.PLAIN, State.MARKER_AGAIN, State.FRESH);

    private final Map<String, Field> fields;
    private final SentBody sent;
    private final BiFunction<String, Lookup, Optional<Lookup>> referenced;
    private final Map<String, NotTaken> everNotTaken = new LinkedHashMap<>();
    private Lookup needed;

    FailureChanges(final Map<String, Field> fields, final SentBody sent,
            final BiFunction<String, Lookup, Optional<Lookup>> referenced) {
        this.fields = fields;
        this.sent = sent;
        this.referenced = referenced;
    }

    // The lookup a field the failure names needs a row for, if one does. The values offered are read from the
    // response; the sentences from it and the messages of the exceptions the request met
    Optional<Lookup> fromText(final TryOutcome outcome) {
        needed = null;
        OfferedValues.of(outcome.getText(), sent.values()).forEach(this::offered);
        final String text = FailureText.codesAsWords(outcome.getThrown() == null ? outcome.getText()
                : outcome.getText() + "\n" + FailureText.asProse(outcome.getThrown()));
        final Set<String> notTaken = FailureText.notTaken(text, fields.keySet());
        notTaken.forEach(field -> notTaken(field, text));
        final Set<String> quoted = MissingIds.orQuoted(text, sent.held().unconfirmed(), sent.values());
        final Set<String> subjects = FailureText.subjects(text, fields.keySet(), sent::sends);
        quoted.removeAll(sent.changed());
        subjects.removeAll(sent.changed());
        subjects.removeAll(quoted);
        subjects.removeAll(notTaken);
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

    // A field the try lacked: added, if not sent; one the document lacks made a field, its example a plain value
    private void missing(final String name, final String type) {
        fields.computeIfAbsent(name, made -> Field.builder().name(made).type(type)
                .example(FirstBody.plainOfType(type)).build());
        if (!sent.sends(name) && !sent.changed().contains(name)) {
            added(name);
        }
    }

    // What the code showed: each field the try lacked, added; each text field the code takes only some values of, the
    // first of them
    private void fromCode(final TryOutcome outcome) {
        outcome.getMissing().forEach(this::missing);
        TakenValues.offers(fields, sent.values(), outcome.getCodeValues()).forEach(this::offered);
    }

    // A field a failure offers values: the first of them, once
    private void offered(final String field, final Set<String> values) {
        if (fields.containsKey(field) && !sent.changed().contains(field)) {
            values.stream().findFirst().ifPresent(value -> sent.moveTo(field, State.OFFERED, value));
        }
    }

    // A field a sentence of the failure is about: added if it wasn't sent, as a required field; its example if it
    // holds its marker; a week later if it holds the run's date (see holdsRunDate); the other value if it is true or
    // false; else left out. A row's id, or a date made later, is kept.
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

    // A required field not sent: the value it held when dropped, else a row for the lookup it was left out after, else
    // its example, the value most likely accepted, even if another field gives it too (see SharedExamples), else its
    // marker again. One a failure said isn't taken stays out: what makes it required is another field sent, which
    // falling back to leaving out the optional fields takes out
    private void added(final String field) {
        if (!everNotTaken.containsKey(field)) {
            required(field);
        }
    }

    private void required(final String field) {
        sent.states().require(field);
        if (sent.restored(field)) {
            return;
        }
        final Optional<Lookup> lookup = sent.states().lookupLeftOutFor(field);
        if (lookup.isPresent()) {
            needed = referenced.apply(field, lookup.get()).orElse(null);
        } else {
            final String example = fields.get(field).getExample();
            if (example == null || !sent.moveTo(field, State.EXAMPLE, example)) {
                sent.markerAgain(field);
            }
        }
    }
}
