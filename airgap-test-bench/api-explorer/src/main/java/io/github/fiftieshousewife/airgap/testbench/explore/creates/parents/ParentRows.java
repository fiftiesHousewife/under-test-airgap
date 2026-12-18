package io.github.fiftieshousewife.airgap.testbench.explore.creates.parents;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rows the creates made, by the table each made a row in, for the path of a create under an id: each of its path
 * fields given the value of the newest row the create of the collection before it made (see NewestRows). {@code POST
 * /loans/{loanId}/charges} gets the newest row of the table {@code POST /loans} made a row in. Where the path before
 * a field is no create's, the create named by the path's nearest part is the parent: {@code POST /clients} for
 * {@code POST /client/{clientId}/addresses}.
 */
public final class ParentRows {

    private static final Pattern PATH_FIELD = Pattern.compile("/\\{([^}/]+)}");

    private final BiFunction<String, String, Optional<String>> newest;
    private final Map<String, String> tables = new LinkedHashMap<>();
    private final Set<String> ran = new HashSet<>();

    /** @param newest the newest row's value for a path field, by the table's name and the field's (see NewestRows) */
    public ParentRows(final BiFunction<String, String, Optional<String>> newest) {
        this.newest = newest;
    }

    /**
     * @param ended how each create ended, by its route, the table of each that made a row kept
     * @return the same
     */
    public Map<String, Next> keep(final Map<String, Next> ended) {
        ended.forEach((create, next) -> {
            ran.add(create);
            if (next.getStep() == Next.Step.SUCCEEDED) {
                tables.put(create, next.getText());
            }
        });
        return ended;
    }

    /**
     * @param create a create, such as {@code POST /loans}
     * @return the table it last made a row in, if it made one
     */
    public Optional<String> tableOf(final String create) {
        return Optional.ofNullable(tables.get(create));
    }

    /**
     * @param create a create, such as {@code POST /loans/{loanId}/charges}
     * @return the values of each of its path fields whose parent made a row, by the field's name
     */
    public Map<String, String> of(final String create) {
        final Map<String, String> values = new LinkedHashMap<>();
        final Matcher field = PATH_FIELD.matcher(create);
        while (field.find()) {
            tableFor(create.substring(0, field.start())).flatMap(table -> newest.apply(table, field.group(1)))
                    .ifPresent(key -> values.put(field.group(1), key));
        }
        return values;
    }

    // The table the create of the path before a field made a row in; else, where that path was run as no create, the
    // table of the create named by one of the parts right before the field, singular or plural, the shortest such
    // create first: POST /clients for /client and POST /loans for /loans/external-id. A part past another field's
    // isn't read, as it names that field's collection
    private Optional<String> tableFor(final String before) {
        if (ran.contains(before)) {
            return tableOf(before);
        }
        final String path = before.substring(before.indexOf(' ') + 1);
        final List<String> parts = Arrays.asList(path.substring(path.lastIndexOf('}') + 1).split("/"));
        Collections.reverse(parts);
        return parts.stream()
                .filter(part -> !part.isEmpty())
                .map(this::namedBy)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .findFirst();
    }

    private Optional<String> namedBy(final String part) {
        return tables.entrySet().stream()
                .filter(made -> isNamed(lastPart(made.getKey()), part))
                .min(Comparator.comparingInt(made -> made.getKey().length()))
                .map(Map.Entry::getValue);
    }

    private static boolean isNamed(final String last, final String part) {
        return last.equals(part) || last.equals(part + "s") || part.equals(last + "s");
    }

    private static String lastPart(final String create) {
        return create.substring(create.lastIndexOf('/') + 1);
    }

    /**
     * @param create a create, under an id or not
     * @return whether each of its path fields has a value: always, for a create at the top level
     */
    public boolean isReady(final String create) {
        return unmade(create).isEmpty();
    }

    /**
     * @param create a create, under an id or not
     * @return the create of its first parent with no row made, as {@code POST /loans} for {@code POST
     *     /loans/{loanId}/charges}; empty if every parent made one
     */
    public String unmade(final String create) {
        final Map<String, String> values = of(create);
        final Matcher field = PATH_FIELD.matcher(create);
        while (field.find()) {
            if (!values.containsKey(field.group(1))) {
                return create.substring(0, field.start());
            }
        }
        return "";
    }
}
