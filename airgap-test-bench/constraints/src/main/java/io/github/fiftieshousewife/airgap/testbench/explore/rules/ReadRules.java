package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.AcceptedNames;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparedPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.TriedComparisons;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.FieldPaths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** What each source reads about a create's fields, as rules for its {@link CreateRequestRules}. */
public final class ReadRules {

    private ReadRules() {
    }

    /**
     * @param tried the comparisons a try's request met, and the places it passed
     * @param body the try's body, by each field's path
     * @param where where the comparisons were read, such as the request's id
     * @return for each field the comparisons were of, the closed set they show and the values to try they give; and a
     *     {@code notTaken} rule for each field sent that the code doesn't accept (see AcceptedNames)
     */
    public static List<Rule> compared(final TriedComparisons tried, final Map<String, String> body,
            final String where) {
        final List<Rule> rules = new ArrayList<>();
        ComparedPaths.byKeyword(tried, body).forEach((path, byKeyword) -> byKeyword.forEach((keyword, values)
                -> rules.add(Rule.builder()
                        .fieldPath(path)
                        .keyword(keyword)
                        .values(values)
                        .source(RuleSource.COMPARISON)
                        .readAt(where)
                        .build())));
        AcceptedNames.refused(tried.getComparisons(), body).forEach(path -> rules.add(Rule.builder()
                .fieldPath(path)
                .kind(RuleKind.NOT_TAKEN)
                .values(Collections.singleton(body.get(path)))
                .source(RuleSource.COMPARISON)
                .readAt(where)
                .build()));
        return rules;
    }

    /**
     * @param values values to try, by the last part of a field's name, as the class files near a failure give them
     * @param paths the create's fields' whole paths
     * @param about the evidence and where the values were read, as a rule with no path yet
     * @return for each path whose last part has values, those values as {@code examples}
     */
    public static List<Rule> byLastPart(final Map<String, List<String>> values, final Collection<String> paths,
            final Rule about) {
        return paths.stream().filter(path -> values.containsKey(FieldPaths.lastName(path)))
                .map(path -> about.toBuilder().fieldPath(path).kind(RuleKind.EXAMPLES).clearValues()
                        .values(values.get(FieldPaths.lastName(path))).build())
                .collect(Collectors.toList());
    }

    /**
     * @param checks what the validators at a failure's frames check, by the name or path the code reads each field by
     * @param sent the paths of the fields the try sent, each check's field found among them (see FieldPaths)
     * @param where where the checks were read
     * @return a rule for each constraint on a field sent, from the bytecode
     */
    public static List<Rule> checked(final Map<String, Declared> checks, final Collection<String> sent,
            final String where) {
        final List<Rule> rules = new ArrayList<>();
        checks.forEach((name, declared) -> FieldPaths.in(name, sent).ifPresent(path -> rules.addAll(declared(declared,
                Rule.builder()
                        .fieldPath(path)
                        .kind(RuleKind.OTHER)
                        .source(RuleSource.BYTECODE)
                        .readAt(where)
                        .build()))));
        return rules;
    }

    /**
     * @param declared what the constraints on one field hold
     * @param about the field's path, the evidence and where it was read, as a rule with no keyword yet
     * @return a rule for each: {@code required}, each limit by its keyword, and {@code enum} for a closed set
     */
    public static List<Rule> declared(final Declared declared, final Rule about) {
        final List<Rule> rules = new ArrayList<>();
        if (declared.isRequired()) {
            rules.add(about.toBuilder().kind(RuleKind.REQUIRED).clearValues().build());
        }
        declared.getLimits().forEach((keyword, value) -> rules.add(about.toBuilder().keyword(keyword).clearValues()
                .values(Collections.singletonList(value)).build()));
        if (!declared.getAllowed().isEmpty()) {
            rules.add(about.toBuilder().kind(RuleKind.ENUM).clearValues().values(declared.getAllowed()).build());
        }
        return rules;
    }
}
