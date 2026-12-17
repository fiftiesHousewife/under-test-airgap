---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# Each create's rules are one ruleset, found before the first try and never changed, kept apart from the values to try and from what the tries showed

## Context and Problem Statement

A create's model, `CreateRules`, changes as its tries go. Readers add rules after each failure, `refute` strikes a
rule a try disproved, and `settled` keeps how each conflict was resolved. The values to try that a comparison gives
are kept as `examples` rules beside what the code requires, at the same rank.

On the trial application this caused failures in four creates. A value that passed a check was replaced by the
check's constant, because the constant was a rule and the value was not among its values. One failure gave two bodies
in two creates, depending on whether the failure before it carried a lookup that missed. The causes are traced in
[Why rules are still missed](../explorer-plan.md#9-why-rules-are-still-missed-the-causes-under-the-failures).

## Considered Options

* **The model as it is: one mutable set of rules and guesses, changed by each try**  
  No rework. A guess keeps outranking what a try proved, and a create's result keeps depending on the order of its
  failures.
* **One ruleset for each create, built before the first try and never changed. A rule found later makes a new
  version. The values to try and the observations of each try are kept apart**  
  The rules are what the application requires. The values to try are worked out from the rules and the observations
  for each try, and never kept as rules. The observations (each try's values, outcomes, failure and its site) are only
  added to. Each try records the version of the ruleset it was chosen from, so a run shows why each body was sent.
* **Rules only from before the first try, with nothing added after**  
  Simplest. Loses the rules only a message states, and those in code the readers can't reach, which some creates need.

## Decision Outcome

Chosen by the maintainers in conversation: **one ruleset for each create, found before the first try and never
changed, with a new version for a rule found later, kept apart from the values to try and from the observations.**
Every constraint, from the bytecode, the database schema, the SQL a request ran and the API document, belongs in it.
Each kind of rule is a class written through the builder `RuleOf`, so the rules model's kinds and builder are built
before any new kind of rule, the schema's constraints and the references from SQL among them.

### Consequences

* Good: a guess can no longer outrank a rule, so a value that passed a check is no longer replaced by its constant.
* Good: two creates with the same rules and the same failure get the same next body.
* Good: each try's line names the version of the rules it was chosen from.
* Bad: `CreateRules.add` after the first try, `refute`, `refuted` and `settled` go, and the readers that run after a
  failure write a new version instead. This is step 18 of [the explorer plan](../explorer-plan.md#the-steps), after
  steps 2 to 10 of [the plan for one class for each kind of rule](../explorer-rules-model-plan.md#the-steps).
* Bad: the schema's constraints as rules, references with their conditions, relations, row states, selectors and
  groups wait for that step.

## More Information

* Builds on: [The bytecode, the SQL a request ran and the database schema rank together as a field's firmest evidence, and the API document's schema ranks below them](0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md)
* Later decisions that build on this: none yet
* Background: [the explorer plan](../explorer-plan.md#part-3-one-ruleset-for-each-create-found-before-the-first-try-and-never-changed);
  [the up-front rule discovery plan](../up-front-rule-discovery-plan.md)
