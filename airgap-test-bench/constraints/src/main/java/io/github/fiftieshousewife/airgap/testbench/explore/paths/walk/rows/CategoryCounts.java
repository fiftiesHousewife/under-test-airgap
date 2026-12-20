package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** How many paths check each kind of rule, at how many sites, and the fields they check most often. */
public final class CategoryCounts {

    private static final int SHOWN = 8;
    private final Categories kinds;

    /** @param rows the stand-in database's rows, read through the application's mapping */
    public CategoryCounts(final DbRows rows) {
        this.kinds = new Categories(rows);
    }

    /**
     * @param paths the paths to each error site
     * @return a line for each kind of rule, then the sites most paths of that kind reach, then the fields checked
     */
    public List<String> of(final List<PathTo> paths) {
        final List<String> out = new ArrayList<>();
        paths.stream()
                .collect(Collectors.groupingBy(kinds::of, () -> new EnumMap<>(Category.class), Collectors.toList()))
                .forEach((kind, ofKind) -> out.addAll(lines(kind, ofKind)));
        return out;
    }

    private List<String> lines(final Category kind, final List<PathTo> paths) {
        final Map<String, Long> sites = paths.stream()
                .collect(Collectors.groupingBy(CategoryCounts::site, TreeMap::new, Collectors.counting()));
        final List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "category %s: %d paths, %d sites", kind, paths.size(), sites.size()));
        out.addAll(mostOften(sites));
        final Map<String, Long> checked = paths.stream()
                .collect(Collectors.groupingBy(this::checked, HashMap::new, Collectors.counting()));
        out.add("  checked, with a site that checks them:");
        out.addAll(mostOften(checked));
        return out;
    }

    private String checked(final PathTo p) {
        final Set<String> fields = kinds.checkedBy(p);
        return fields.size() > SHOWN ? fields.size() + " fields at " + site(p) : fields + " at " + site(p);
    }

    private static String site(final PathTo p) {
        return p.getSite().getWhere() + " " + Codes.render(p.getSite().getCode());
    }

    private static <K> List<String> mostOften(final Map<K, Long> counts) {
        return counts.entrySet()
                .stream()
                .sorted(Map.Entry.<K, Long>comparingByValue().reversed())
                .limit(SHOWN)
                .map(e -> String.format(Locale.ROOT, "  %d  %s", e.getValue(), e.getKey()))
                .collect(Collectors.toList());
    }
}
