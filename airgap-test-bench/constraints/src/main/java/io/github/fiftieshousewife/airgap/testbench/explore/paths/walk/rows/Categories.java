package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The kind of rule each path to an error site checks, read from its last condition, which is the site's own check,
 * and from the conditions on other body fields before it. The kinds are taken in the order a body is built: the rows
 * it refers to, the fields it must send, those it must send only when other fields hold, a value checked alone, and
 * values checked together or against rows.
 */
public final class Categories {

    private final DbRows rows;
    private final CheckedFields checking;

    /** @param rows the stand-in database's rows, read through the application's mapping */
    public Categories(final DbRows rows) {
        this.rows = rows;
        this.checking = new CheckedFields(rows);
    }

    /** The kinds of rule, in the order a body is built to meet them. */
    public enum Category {
        PREREQUISITE, REQUIRED, CONDITIONALLY_REQUIRED, SIMPLE, COMPLEX, NOT_ON_BODY
    }

    /**
     * @param p a path to an error site
     * @return the kind of rule its own check is
     */
    public Category of(final PathTo p) {
        final List<Condition> conditions = p.getConditions();
        if (conditions.isEmpty()) {
            return Category.NOT_ON_BODY;
        }
        final Condition own = conditions.get(conditions.size() - 1);
        if (isMissingRow(own)) {
            return Category.PREREQUISITE;
        }
        if (RowTerms.requiredField(own) != null) {
            return isConditional(conditions, own) ? Category.CONDITIONALLY_REQUIRED : Category.REQUIRED;
        }
        return onFields(own);
    }

    // A check on rows alone is a row's state; one on a body field is a validation, simple where it checks one field
    // and nothing stored, or only the settings other fields are read in, as a locale and a date format are checked
    // together
    private Category onFields(final Condition own) {
        final Set<String> checked = checking.of(own);
        if (rows.isOnRows(own)) {
            return checked.isEmpty() ? Category.PREREQUISITE : Category.COMPLEX;
        }
        return checked.isEmpty() ? ofSettings(own) : ofChecked(checked);
    }

    private static Category ofSettings(final Condition own) {
        return PathFields.fields(own).isEmpty() ? Category.NOT_ON_BODY : Category.SIMPLE;
    }

    private static Category ofChecked(final Set<String> checked) {
        return checked.size() == 1 ? Category.SIMPLE : Category.COMPLEX;
    }

    /**
     * @param p a path to an error site
     * @return the body fields its own check checks: those it reads other than as the keys of the rows it finds, or
     *     to make the locale or the format another field is read in; where it checks only rows, that one is found or
     *     what it holds, the fields that key them
     */
    public Set<String> checkedBy(final PathTo p) {
        final List<Condition> conditions = p.getConditions();
        if (conditions.isEmpty()) {
            return Collections.emptySet();
        }
        final Condition own = conditions.get(conditions.size() - 1);
        final Set<String> checked = isMissingRow(own) ? Collections.emptySet() : checking.of(own);
        return checked.isEmpty() && isOnRowsAlone(own)
                ? CheckedFields.withoutHolders(PathFields.fields(own))
                : checked;
    }

    private boolean isOnRowsAlone(final Condition own) {
        return isMissingRow(own) || rows.isOnRows(own);
    }

    // Whether a condition holds when a find gave no row: a null from any other call is a field left out
    private boolean isMissingRow(final Condition own) {
        final Term missing = RowTerms.missingRow(own);
        return missing != null && RowTerms.isRow(missing, rows::isFind);
    }

    // Whether a condition before the site's own check reads a body field the check does not
    private static boolean isConditional(final List<Condition> conditions, final Condition own) {
        return !triggers(conditions, own).isEmpty();
    }

    /**
     * @param p a path to an error site
     * @return the conditions before its own check that read a body field the check does not: those it is checked under
     */
    public List<Condition> triggersOf(final PathTo p) {
        final List<Condition> conditions = p.getConditions();
        return conditions.isEmpty()
                ? Collections.emptyList()
                : triggers(conditions, conditions.get(conditions.size() - 1));
    }

    private static List<Condition> triggers(final List<Condition> conditions, final Condition own) {
        final Set<String> checked = PathFields.fields(own);
        return conditions.subList(0, conditions.size() - 1)
                .stream()
                .filter(c -> PathFields.fields(c).stream().anyMatch(f -> !checked.contains(f)))
                .collect(Collectors.toList());
    }
}
