package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.UndecidedCause;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.Value;

/**
 * What the analysis didn't know before the first request, so a gap is seen before a request is sent, not after it
 * fails: each error site a way reaches with no conditions, which a reader that lost them made; each site still
 * undecided for the body chosen, with why (see {@link UndecidedCause}); and each place the API document and the code
 * disagree, a field whose example is of another kind than the code reads, or one the example holds that the chosen
 * body leaves out.
 */
@Value
public class Gaps {

    List<String> unconditioned;
    List<String> undecided;
    List<String> conflicts;

    static Gaps of(final List<PathTo> paths, final Choosing choosing) {
        final Tally tally = Tally.of(paths, choosing.getBody(), choosing.getJudge());
        final List<String> conflicts = new ArrayList<>(choosing.getJudge().getKinds().getConflicts());
        final Set<FieldPath> sent = ExampleKinds.of(choosing.getBody()).keySet();
        ExampleKinds.of(choosing.getExample()).keySet().stream()
                .filter(field -> !sent.contains(field))
                .forEach(field -> conflicts.add(String.format(Locale.ROOT,
                        "%s: the example holds it; the code allows no body that sends it", field)));
        return new Gaps(
                sites(paths.stream().filter(path -> path.getConditions().isEmpty()).collect(Collectors.toList())),
                undecidedSites(paths, tally, choosing.getJudge().of(choosing.getBody())),
                Collections.unmodifiableList(conflicts));
    }

    // Each undecided site once, with why its first undecided path is undecided
    private static List<String> undecidedSites(final List<PathTo> paths, final Tally tally, final Verdicts verdicts) {
        final Map<String, String> sites = new LinkedHashMap<>();
        IntStream.range(0, paths.size())
                .filter(each -> tally.of(each) == Verdict.UNDECIDED)
                .mapToObj(paths::get)
                .forEach(path -> sites.computeIfAbsent(site(path), site -> String.format(Locale.ROOT, "%s: %s", site,
                        verdicts.causeOf(path).map(Gaps::words).orElse("decided"))));
        return Collections.unmodifiableList(new ArrayList<>(sites.values()));
    }

    private static String words(final UndecidedCause cause) {
        return cause.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String site(final PathTo path) {
        return String.format(Locale.ROOT, "%s %s", path.getSite().getWhere(), path.getSite().code());
    }

    private static List<String> sites(final List<PathTo> paths) {
        final Set<String> sites = new LinkedHashSet<>();
        paths.forEach(path -> sites.add(site(path)));
        return Collections.unmodifiableList(new ArrayList<>(sites));
    }
}
