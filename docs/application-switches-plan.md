# Finding the settings an application's code switches on

The draft plan for finding the [switches](../GLOSSARY.md#switch) an old application's code branches on (a business
date, whether two-factor login is on, a feature flag), from its bytecode and from the requests the explorer sends,
and for setting them so a create can succeed and a generated test runs as the explorer's request did.

## What it is

Old applications change what a request does by settings read at run time, not by the request:

| Switch | What changes |
|---|---|
| A business date | A loan is disbursed, or a payment falls due, against the application's date, not the machine's |
| Two-factor login on | Each login needs a code sent by mail or text |
| A feature flag | A create takes another path, or is blocked |
| A setting of a module | A field is required, or a closed set grows, while the setting holds |

Today the explorer sees only the failure. A create blocked because a switch is off looks like a value it hasn't found
yet, so it tries values until its budget ends. The code-only plan lists such a check as
[a setting or a row's state](code-only-validations-plan.md#the-kinds), which belongs to
[prerequisites through the API](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md),
not to a field's rules.

## Where switches are read from

| Source | Forms in the bytecode | Example |
|---|---|---|
| A framework's configuration | `Environment.getProperty` with a constant name; a field marked `@Value("${...}")`; a class marked `@ConditionalOnProperty` | `@Value("${security.two-factor.enabled}") boolean twoFactor` |
| The JVM and the process | `System.getProperty`, `System.getenv`, `Properties.getProperty`, each with a constant name | `System.getProperty("app.business.date")` |
| A settings table | A read by a constant name through the application's own service or repository, whose result is branched on | `configurationService.isEnabled("enable-business-date")` over a row of a configuration table |
| A feature-flag library | `isEnabled` or `isActive` with a constant name, from Togglz, FF4J or Unleash | `featureManager.isActive(Features.NEW_REPAYMENTS)` |
| A business date | A date returned by a settings read, compared with a date the request sent | `transactionDate.isAfter(businessDateService.getBusinessDate())` |

## Two ways to find them

| Way | What it finds | How |
|---|---|---|
| Reading the class files | Every place a setting is read by name, and whether the code branches on the value | The calls and annotations above, with a constant name; the value followed to a branch, as the [guards' reader](../airgap-test-bench/constraints/src/main/java/io/github/fiftieshousewife/airgap/testbench/explore/guards) follows a check |
| While a request runs | The switches a request met, and the value each held | The agent's comparison probes already record a branch on a boolean a getter returned, and a date's comparison with another; the setting's name comes from the call that read the value, and the row it came from from the SQL record |

The two are joined by the class, method and line, as the code's comparisons and the bytecode's rules are.

## What the explorer does with a switch

- **Lists it.** The test bench's report and console list each switch: its name, where the code reads it, the value
  the run met, and where it is set (a property, an environment variable, a settings row).
- **Sets it when a create fails on it.** A create that fails on a branch over a switch needs the switch set the
  other way. That is a prerequisite: set through the application's API first, where it has a request for settings,
  and with SQL only where it has none, kept in the baseline.
- **Sends dates by the business date.** Where the code compares a sent date with a business date, the explorer's
  dates are relative to that date, not the run's.
- **Records it in the generated tests.** Each test sets the switches its request ran with before it sends the
  request, so a test written with two-factor login off doesn't fail where it is on.

## The steps

Each step is shown first on the small lending API, with a test that fails without it.

1. **The lending API's switches.** A settings table with a business date and a two-factor setting, each read through
   the API's own service, and a create that fails on each.
2. **Reading the class files.** Find each setting read by a constant name, and each `@Value` and
   `@ConditionalOnProperty`, and list them in the report.
3. **The agent ties a branch to its setting.** A branch on a value a settings read returned is recorded with the
   setting's name.
4. **Setting a switch.** A create that failed on a switch's branch sets it through the API, else with SQL, and tries
   again.
5. **The business date.** Dates sent relative to it.
6. **The generated tests set the switches.**
7. **A trial on a real application** with a business date and two-factor login.

## Open questions

- A switch read once at start, such as a bean made only while a property holds, can't change for one request: list
  it only, or start the application again with it set?
- A switch that weakens a check, such as two-factor login off, makes the explorer's work easier. Which value should
  the generated tests run with: the one the run needed, or the production one where it is known?
