package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * An endpoint's paths turned into rules, one for each check: an error site's instruction, with the code it reports and
 * the fields it checks there, so a check a validator shared by many fields makes is a rule for each field, and the
 * same check reached by many calls is one. The paths to it are merged: their kinds, one where they agree and complex
 * where they differ; the conditions on other fields each is checked under; and each path's own check, once, as a case.
 */
public final class RuleReading {

    private static final int MOST_SHOWN = 300;

    private final Walker walker;
    private final Categories kinds;
    private final RuleDecision decision;

    /** @param walker the walker that read the paths, for each site's exception and the application's classes */
    public RuleReading(final Walker walker) {
        this.walker = walker;
        final DbRows rows = new DbRows(() -> walker);
        this.kinds = new Categories(rows);
        this.decision = new RuleDecision(walker, rows);
    }

    /**
     * @param paths an endpoint's paths to its error sites, the last the walker read, as a rule is decided by the
     *     summaries it kept while reading them
     * @return a rule for each check, in the order of their sites' places
     */
    public List<Rule> of(final List<PathTo> paths) {
        return paths.stream()
                .filter(p -> !Site.ROW_SAVED.equals(p.getSite().getKind()))
                .collect(Collectors.groupingBy(this::checkOf, TreeMap::new, Collectors.toList()))
                .values()
                .stream()
                .map(this::ruleOf)
                .collect(Collectors.toList());
    }

    private String checkOf(final PathTo p) {
        final Site site = p.getSite();
        return String.join(" ", site.getPlace(), site.getKind(), Codes.render(site.getCode()),
                String.valueOf(new TreeSet<>(kinds.checkedBy(p))));
    }

    private Rule ruleOf(final List<PathTo> atSite) {
        final Site site = atSite.get(0).getSite();
        return decision.decided(atSite, Rule.builder()
                        .site(site.getWhere())
                        .code(Codes.render(site.getCode()))
                        .arguments(site.getArguments()
                                .stream()
                                .map(a -> shown(String.valueOf(a)))
                                .collect(Collectors.toList()))
                        .status(walker.outcomes().statusOf(site.exception()))
                        .kind(kindOf(atSite))
                        .fields(new ArrayList<>(atSite.stream()
                                .flatMap(p -> kinds.checkedBy(p).stream())
                                .collect(Collectors.toCollection(TreeSet::new))))
                        .triggers(alternatives(atSite))
                        .cases(once(atSite.stream().map(RuleReading::ownCheck))))
                .build();
    }

    private Category kindOf(final List<PathTo> atSite) {
        final Set<Category> each = atSite.stream()
                .map(kinds::of)
                .collect(Collectors.toSet());
        return each.size() == 1 ? each.iterator().next() : Category.COMPLEX;
    }

    private static Condition ownCheck(final PathTo p) {
        final List<Condition> conditions = p.getConditions();
        return conditions.isEmpty() ? null : conditions.get(conditions.size() - 1);
    }

    // Each path's conditions on other fields, which hold together, as one alternative, simplified (see
    // TriggerAlternatives), in the order of their text
    private List<List<String>> alternatives(final List<PathTo> atSite) {
        return TriggerAlternatives.of(atSite.stream()
                        .map(kinds::triggersOf)
                        .collect(Collectors.toList()))
                .stream()
                .map(alternative -> once(alternative.stream()))
                .sorted(Comparator.comparing(String::valueOf))
                .collect(Collectors.toList());
    }

    static List<String> once(final Stream<Condition> conditions) {
        return new ArrayList<>(conditions
                .filter(c -> c != null)
                .map(c -> shown(String.valueOf(c)))
                .collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    // A term or a condition as text, cut to a length a person can read, with how much was cut: the solve reads the
    // paths, which hold it whole
    static String shown(final String text) {
        return text.length() <= MOST_SHOWN
                ? text
                : String.format(Locale.ROOT, "%s ... (%d characters more)", text.substring(0, MOST_SHOWN),
                        text.length() - MOST_SHOWN);
    }
}
