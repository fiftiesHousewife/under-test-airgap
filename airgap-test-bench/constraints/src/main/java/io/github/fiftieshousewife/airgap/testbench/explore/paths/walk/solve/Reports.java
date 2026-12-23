package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Prerequisites;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a solve reports: the paths still taken, the body chosen, and why each undecided path is undecided

final class Reports {

    private static final Pattern OWNER = Pattern.compile("p0\\.[\\w.$]*\\.(\\w+\\()");
    private static final Pattern MERGE_START = Pattern.compile("anyOf\\[null, ");

    private final Solve s;

    Reports(final Solve s) {
        this.s = s;
    }

    private Optional<Condition> firstUndecided(final PathTo p) {
        return p.getConditions()
                .stream()
                .filter(c -> s.evaluating.eval(c) == Solve.UNKNOWN)
                .findFirst();
    }

    void whyMaybe(final List<PathTo> paths) {
        final Map<String, Integer> why = new TreeMap<>();
        paths.stream()
                .filter(p -> s.judging.state(p) == State.MAYBE)
                .map(this::firstUndecided)
                .filter(Optional::isPresent)
                .forEach(c -> why.merge(shape(c.get()), 1, Integer::sum));
        s.out.println("maybes by their first undecided condition:");
        why.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(25)
                .forEach(e -> s.out.println("  " + e.getValue() + "  " + e.getKey()));
    }

    void report(final List<PathTo> paths) {
        final Map<State, Long> by = paths.stream().collect(Collectors.groupingBy(s.judging::state,
                () -> new EnumMap<>(State.class), Collectors.counting()));
        s.out.println("paths: " + by);
        s.out.println("verdicts judged " + s.judging.judged + ", remembered " + s.judging.remembered);
        s.out.println("probed: " + s.reflecting.probed());
        s.reflecting.blockedWrites.byCall()
                .forEach((call, why) -> s.out.println("  write blocked: " + call + ": " + why));
        paths.stream()
                .filter(p -> s.judging.state(p) == State.FIRES)
                .map(this::describe)
                .distinct()
                .limit(15)
                .forEach(x -> s.out.println("  still fails: " + x));
        s.out.println("body: " + JsonWriting.of(s.body));
    }

    String describe(final PathTo p) {
        return p.getSite().getWhere() + " " + Codes.render(p.getSite().getCode()) + "  IF " + p.getConditions()
                .stream()
                .filter(this::isShown)
                .map(String::valueOf)
                .collect(Collectors.joining(" & "));
    }

    // A condition on the body that holds, and any condition that compares with the body
    private boolean isShown(final Condition c) {
        return Boolean.TRUE.equals(s.evaluating.eval(c)) && BodyPaths.mentionsBody(c.getLeft())
                || BodyPaths.mentionsBody(c.getRight());
    }

    Set<String> firedSites(final List<PathTo> paths) {
        return paths.stream()
                .filter(q -> s.judging.state(q) == State.FIRES)
                .map(q -> q.getSite().getWhere() + " " + Codes.render(q.getSite().getCode()))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    // The sites that fire, each once however many paths reach it: an edit that only cuts the paths to a site that
    // still fails ends no error the application reports
    int firingCount(final List<PathTo> paths) {
        return (int) paths.stream()
                .filter(p -> s.judging.state(p) == State.FIRES)
                .map(p -> p.getSite().getWhere() + " " + Codes.render(p.getSite().getCode()))
                .distinct()
                .count();
    }

    static String shape(final Condition c) {
        final String t = MERGE_START.matcher(OWNER.matcher(String.valueOf(c)).replaceAll("$1")).replaceAll("[");
        return t.length() > 150 ? t.substring(0, 150) : t;
    }

    // Each row the body chosen refers to, as one JSON line, for the chain to make before the request is sent
    void prerequisites(final List<PathTo> paths) {
        new Prerequisites(s.rows, c -> !Boolean.FALSE.equals(s.evaluating.eval(c))).of(paths, s.body)
                .forEach(p -> s.out.println("prerequisite: " + JsonWriting.of(p.asJson())));
    }

    // What the solve reports once it ends: its log, the time spent in the application's methods, the paths still
    // taken, the rows the body refers to, and why the paths still undecided are
    void all(final List<PathTo> paths, final List<PathTo> all) {
        s.log.forEach(s.out::println);
        s.judging.anyBody.forEach(w -> s.out.println("fires whatever the body: " + w));
        s.out.println("time in the application's methods, by method: calls, seconds");
        s.reflecting.timings.entrySet().stream()
                .sorted((x, y) -> Long.compare(y.getValue()[1], x.getValue()[1]))
                .limit(15)
                .forEach(e -> s.out.printf(Locale.ROOT, "  %6d  %7.1f  %s%n", e.getValue()[0], e.getValue()[1] / 1e9,
                        e.getKey()));
        report(paths);
        prerequisites(all);
        whyMaybe(paths);
        if (s.option("explain") != null) {
            new Explaining(s).explain(paths);
        }
    }
}
