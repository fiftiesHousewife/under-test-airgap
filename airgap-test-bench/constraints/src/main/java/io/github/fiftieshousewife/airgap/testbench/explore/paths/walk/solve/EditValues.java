package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.EnumNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The values a field might be set to so a condition no longer holds, most likely first: the text the condition quotes,
// the values it compares with and their neighbours, the dates near those it compares with, the ids of rows it finds,
// the names of the enums it reads, then a few of each kind
final class EditValues {

    private static final Pattern DATE_NAME = Pattern.compile("date", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]{2,})\"");
    private static final int DEEPEST_DATE = 12;
    private static final long SMALL_NUMBERS = 4;
    private final Solve s;

    EditValues(final Solve s) {
        this.s = s;
    }

    List<Object> of(final Condition c, final String field) {
        final Set<Object> vs = new LinkedHashSet<>();
        final String name = field.substring(field.lastIndexOf('.') + 1);
        addQuoted(c, name, vs);
        Stream.of(c.getLeft(), c.getRight() == null ? new Unknown("none") : c.getRight())
                .flatMap(EditValues::compared)
                .forEach(side -> vs.addAll(sideValues(side, field)));
        if (DATE_NAME.matcher(name).find()) {
            nearDates(c, field, vs);
        }
        typeValues(c.getOperator(), vs);
        s.rows.idsIn(c.getLeft(), 0).forEach(vs::add);
        s.rows.idsIn(c.getRight(), 0).forEach(vs::add);
        vs.addAll(EnumNames.of(s.app, c));
        namedValues(name, vs);
        fewOfEachKind(vs);
        vs.remove(null);
        return new ArrayList<>(vs);
    }

    private static void addQuoted(final Condition c, final String name, final Set<Object> vs) {
        final Matcher quoted = QUOTED.matcher(String.valueOf(c));
        while (quoted.find()) {
            if (!quoted.group(1).equals(name)) {
                vs.add(quoted.group(1));
            }
        }
    }

    // A value the condition compares with, and those either side of it, where that side doesn't read the field
    private List<Object> sideValues(final Term side, final String field) {
        final Object v = PathFields.fieldsIn(side).contains(field) ? Solve.UNKNOWN : s.evaluating.eval(side);
        if (v instanceof Number) {
            final long n = ((Number) v).longValue();
            return Arrays.asList(n, n + 1, n - 1);
        }
        if (v instanceof Boolean) {
            return Arrays.asList(v, !(Boolean) v);
        }
        return v instanceof LocalDate ? aroundDay((LocalDate) v) : textOnly(v);
    }

    // A side of a condition, or what a call to equals on that side compares
    private static Stream<Term> compared(final Term side) {
        return side instanceof CallTo && "equals".equals(((CallTo) side).getName())
                ? Stream.concat(Stream.of(((CallTo) side).getReceiver()), ((CallTo) side).getArguments().stream())
                : Stream.of(side);
    }

    private static List<Object> textOnly(final Object v) {
        return v instanceof String && !((String) v).isEmpty() ? Collections.singletonList(v) : Collections.emptyList();
    }

    private void nearDates(final Condition c, final String field, final Set<Object> vs) {
        Stream.concat(datesIn(c.getLeft(), field, 0), datesIn(c.getRight(), field, 0))
                .distinct()
                .collect(Collectors.toList())
                .forEach(day -> vs.addAll(aroundDay(day)));
    }

    // The day before, the day, and the day after, as the body sends dates
    private List<Object> aroundDay(final LocalDate day) {
        return Arrays.asList(s.bodyEdits.asSent(day.minusDays(1)), s.bodyEdits.asSent(day),
                s.bodyEdits.asSent(day.plusDays(1)));
    }

    private static void typeValues(final String operator, final Set<Object> vs) {
        if ("not object".equals(operator)) {
            vs.add(new LinkedHashMap<String, Object>());
        }
        if ("not array".equals(operator)) {
            vs.add(new ArrayList<Object>());
        }
    }

    private static void namedValues(final String name, final Set<Object> vs) {
        if (DATE_NAME.matcher(name).find()) {
            vs.add("01 January 2024");
        }
        if ("locale".equals(name)) {
            vs.add("en");
        }
        if ("dateFormat".equals(name)) {
            vs.add("dd MMMM yyyy");
        }
    }

    private static void fewOfEachKind(final Set<Object> vs) {
        for (long n = 0; n <= SMALL_NUMBERS; n++) {
            vs.add(n);
        }
        vs.addAll(Arrays.asList(true, false, "x"));
    }

    private Stream<LocalDate> dateOf(final Term e) {
        final Object v = s.evaluating.eval(e);
        return v instanceof LocalDate ? Stream.of((LocalDate) v) : Stream.empty();
    }

    // The dates a term compares a field with: each part of it that does not read the field, evaluated
    private Stream<LocalDate> datesIn(final Term e, final String field, final int d) {
        if (e == null || d > DEEPEST_DATE) {
            return Stream.empty();
        }
        if (!PathFields.fieldsIn(e).contains(field)) {
            return dateOf(e);
        }
        return e instanceof FieldRead ? Stream.empty() : Terms.parts(e)
                .stream()
                .flatMap(x -> datesIn(x, field, d + 1));
    }
}
