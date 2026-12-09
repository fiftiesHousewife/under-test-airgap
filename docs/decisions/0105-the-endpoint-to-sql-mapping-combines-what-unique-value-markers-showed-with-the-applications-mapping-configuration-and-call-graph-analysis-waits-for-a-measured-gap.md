---
status: accepted
decision-makers: Airgap maintainers
group: How it works
---

# The endpoint-to-SQL mapping combines what unique value markers showed with the application's mapping configuration, and call graph analysis waits for a measured gap

## Context and Problem Statement

The endpoint-to-SQL mapping maps each parameter to the column its unique value marker reached. It can map only a
parameter whose request gets as far as SQL. On an API application tried, most creates stopped at the first id that
named no row, so the marker probes on later parameters never reached SQL. Other sources could map those parameters:
the application's code, read as a call graph, and its mapping configuration. Should the mapping use them, and how?

## Decision Drivers

* A mapping must be true of the application, since the explorer's data and the generated tests are built from it.
* Old applications reach SQL through frameworks that wire calls by reflection and build SQL at run time.
* Nothing may be inferred from a name.
* The work must pay for itself on real applications, measured, not assumed.

## Considered Options

* Unique value markers alone.
* Three sources that fall back in order: unique value markers, then call graph analysis, then configuration.
* Unique value markers and the application's mapping configuration, combined, each mapping marked with where it came
  from; call graph analysis only if a measurement shows both miss much.

## Decision Outcome

Chosen: unique value markers and the mapping configuration, combined, by the maintainers in conversation.

* **Seen.** A mapping a unique value marker showed: the application bound the marker, or a value it drove, to the
  column. It is the ground truth.
* **Configured.** A mapping the application's own mapping configuration names: JPA annotations, Hibernate's mapping
  files, MyBatis's mappers. It is read once, with nothing running, and names the column each entity field is stored
  in, and the tables an endpoint's entities are written to. A parameter is mapped to a column by configuration only
  through the entity field it is bound to, never by its name.
* Each mapping says which it is. Where both name the parameter and they differ, the mapping holds both, and the seen
  one is used.
* **Call graph analysis is not built now.** Once the baseline and its registry of ids let requests reach SQL, the
  mapping is measured on a few endpoints of an API application tried against a call graph tool on Maven Central, such
  as SootUp: what each gets right, wrong and misses. It is built only if that shows a gap the other two leave.

### Consequences

* Good, because a parameter the markers haven't reached yet still has a candidate column, and the explorer can choose
  data for it.
* Good, because the configuration is cheap to read and names columns directly, where a call graph stops at a
  framework's reflection.
* Good, because the mapping keeps the evidence for each mapping, so a person reading it can tell a fact from a
  candidate.
* Bad, because an application that keeps no mapping configuration, such as one that builds its SQL by hand, gains
  nothing from it.
* Bad, because a configured mapping can be wrong where the application changes a value between the request and the
  entity; the marked source and the seen mapping winning bound that.

## More Information

* [The explorer maps each endpoint to the SQL its request causes, and maps each parameter to a column by a unique value it sent](0097-the-explorer-maps-each-endpoint-to-the-sql-its-request-causes-and-maps-each-parameter-to-a-column-by-a-unique-value-it-sent.md)
* [The outermost tables are filled in the baseline, and their keys kept in a registry by table](0100-the-outermost-tables-are-filled-in-the-baseline-and-their-keys-kept-in-a-registry-by-table.md)
* The research on routes found from source in [exploring an application](../exploring-an-application-research.md):
  static route finders missed every parameter and every Struts action on two old applications.
* The plan: [the explorer's data from SQL](../explorer-data-from-sql-plan.md).
