---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# After a route's first 2xx, the explorer sends the optional fields no try sent, in groups it halves on a 400

## Context and Problem Statement

The explorer maps each field a request sends to the column its value is written to or looked up by. A field that no
try sends is never mapped. A route that looks a row up by that column then waits for a row that no create makes.

The explorer changes one optional field at a time from a body that reached a 2xx, in the order the API document lists
the fields. A route gets at most 20 tries. On one application tried, the loan create had 66 optional fields, and the
field holding a loan's external id came after the tries ran out. No loan was made with an external id, so the route
that reads a loan by its external id never got a 2xx.

The [binary chop](../../GLOSSARY.md#binary-chop) sends many optional fields at once, but only for a route that has
never had a 2xx, to find the field a 400 asks for. Once a route has a 2xx, the chop is off.

Optional fields sent together can get a 400 that one sent alone would not: the application takes a field only
without another, or rejects a field the document lists. The document seldom says so (see
[A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail](0114-a-field-an-api-document-lists-that-the-application-rejects-or-takes-only-apart-from-another-gets-a-generated-test-expected-to-fail.md)).

## Considered Options

* **One field at a time, with more tries**  
  Simple, and each 400 blames one field. A create with 66 optional fields needs 66 tries, for every create, and most
  of them repeat SQL already seen.
* **All the fields at once, and stop at a 400**  
  One try when the fields get along, and none mapped when one field is rejected.
* **A coverage chop: groups that halve on a 400, as in delta debugging**  
  Send every unsent optional field at once with a body that reached a 2xx. A 2xx maps the whole group in one try. A
  400 that names fields drops them, and the rest are sent again. A 400 that names none halves the group and tries
  each half; a field that gets a 400 alone is dropped. Delta debugging is the name for this way of narrowing a failing
  input by halving it until the smallest part that fails is left. Fields that get along cost one try; each field to
  drop costs about one more try for each halving, so 66 fields with a few to drop take about ten.
* **Only for a column a waiting route needs**  
  Start the chop only when a route waits on a column no row fills. Fewer tries, but the column is known only once a
  try has sent the field that fills it, which is the thing being looked for.

## Decision Outcome

Chosen in conversation by the maintainers: a coverage chop, started once a route, at its first 2xx.

* The chop sends the optional fields the 2xx try didn't send, each item of an array or object kept whole, with the
  fields of that try.
* A 2xx covers the group, and the next try sends every field left. A 400 naming fields drops the items that hold
  them. A 400 naming none halves the group, and an item sent alone is dropped. Any other response, such as a 404 for a
  row since deleted, sends the group again.
* Each try of the chop counts as progress, as the binary chop's tries do. The route's most tries still apply.
* The fields dropped are kept, as candidates for the mismatches the other record lists.

### Consequences

* Good: each optional field the application takes is sent in a 2xx, so its column is mapped, in a few tries.
* Good: a route that waits for a row with that column filled gets one, made through the create.
* Bad: each create with a 2xx makes a few more requests, and rows with more columns filled.
* Bad: a field dropped for a 400 that named it only because of another field in the group is not mapped. The
  mismatch check sends such a field alone to tell the two apart.
* Files: `airgap-test-bench/loop/.../explore/binarychop/` (`CoverageChop`, `BinaryChops`), `airgap-test-bench/loop/.../explore/routes/Corrections.java`,
  the glossary's [binary chop](../../GLOSSARY.md#binary-chop), and the local-start guide's table of corrections.

## More Information

* Builds on: [A field an API document marks optional that the application requires gets a generated test expected to fail](0111-a-field-an-api-document-marks-optional-that-the-application-requires-gets-a-generated-test-expected-to-fail.md)
* Later decisions that build on this: [A field an API document lists that the application rejects, or takes only apart from another, gets a generated test expected to fail](0114-a-field-an-api-document-lists-that-the-application-rejects-or-takes-only-apart-from-another-gets-a-generated-test-expected-to-fail.md)
* Background: Andreas Zeller and Ralf Hildebrandt, [Simplifying and Isolating Failure-Inducing Input](https://www.st.cs.uni-saarland.de/papers/tse2002/),
  IEEE Transactions on Software Engineering, 2002, which describes delta debugging;
  [the plan for the explorer's data from SQL](../explorer-plan.md).
