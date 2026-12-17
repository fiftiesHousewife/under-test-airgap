# The cases a field's value can meet: research for the explorer

The explorer's rules for a [create](../GLOSSARY.md)'s tries grew one case at a time, mostly from runs on Apache
Fineract. This research takes each rule and asks what other cases the same rule implies: cases Fineract didn't need,
but another application could. It lists every case as a row of a grid, so the person planning the work can see the
whole space, what the explorer does today, and what is missing. Its general rules are agreed, and are part of how
[the explorer's plan](explorer-plan.md#how-a-fields-value-is-chosen) chooses a field's value.

The plan this feeds is [the explorer's plan](explorer-plan.md#how-a-fields-value-is-chosen), which also holds the rules
it reviews.

## How to read the grids

Each grid is one dimension. Each row is one case.

| Column | What it holds |
|---|---|
| Case | The case, with an example of the request and the failure where one helps |
| Evidence | Where the explorer could learn the right value: bytecode, document, exception, SQL, message, schema, rows |
| Today | What the explorer does, with the class and line, or "nothing" |
| Status | **covered**, **partial** or **missing**. **n/a** marks a case with no effect on a request |
| Likely on | The kind of application likely to meet the case |
| Size | S, M or L: a rule in one class, a new reader, or a new kind of reasoning |

Marks in the Case column:

- **(K)** The case, or its exact message, comes from general knowledge of the framework, and the repo doesn't show it.
  The wording of a message can differ between versions.
- **(?)** The reading of the code, or the framework's behaviour, is uncertain and needs a test before it is trusted.

Paths in the Today column start at `<module>/src/main/java/io/github/fiftieshousewife/airgap/testbench/`, in the module [loop's README](../airgap-test-bench/loop/README.md) lists for the package.
A path starting `agent:` starts at `airgap-agent/src/main/java/io/github/fiftieshousewife/airgap/agent/`. A path starting
`lending:` starts at `airgap-test-bench/api-explorer/src/test/java/io/github/fiftieshousewife/airgap/testbench/explore/lending/`. The
rules file is `airgap-test-bench/api-explorer/src/main/resources/io/github/fiftieshousewife/airgap/testbench/explore/servererrors/server-error-causes.json`.

Three facts about the explorer explain many rows:

1. **Every value is text until it is sent.** A try's body is a map of text by field name. The document's type decides
   how the text is written in JSON (`openapi/Field.java:48-63`). A marker sent to an `integer` field is still sent,
   as a JSON string.
2. **A field's "plain" value comes from the document's type.** For a number the plain value is 1. For text it is the
   run's date (`explore/creates/tries/FirstBody.java:42-54`). So a UUID, a currency or a single character
   documented as text gets a date when the explorer falls back to a plain value.
3. **The exceptions come from three places.** The agent keeps an exception that a JAX-RS `ExceptionMapper`, Spring
   MVC's `DispatcherServlet.processHandlerException` or the servlet container meets
   (`agent:start/RouteHooks.java:50-61`). It keeps a message of 500 characters at most, five causes and eight frames
   (`agent:requests/ThrownLines.java:12-14`). An application that catches an exception itself and writes its own 400
   leaves only the response's text.

## 1. Java value types

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| `int`, `long`, `Integer`, `Long` the document types as `integer`. `"termMonths": 1000003` | Document | A large prime as the marker (`explore/endpointsql/UniqueValueMarkers.java:115-116`), written as a JSON number (`openapi/Field.java:58-62`) | covered | All | S |
| A whole number the document types as text, which the code parses. `"officeId": "ag12cd"` fails with `NumberFormatException: For input string: "ag12cd"` | Exception | `NumberInputs.in` matches the JDK's message (`explore/creates/text/NumberInputs.java:23-25, 51-59`). The field is sent 1 (`explore/creates/tries/ExampleOrOut.java:33-36`) | covered | Applications that read a JSON tree by name | S |
| A Jackson-bound primitive `int` or `long`, sent text. (K) `Cannot deserialize value of type 'int' from String "ag12cd": not a valid 'int' value` | Exception, bytecode | The pattern needs `java.lang.` or `java.math.` before the type (`explore/creates/text/NumberInputs.java:24-25`). The marker is still quoted, so the field gets its example, else its plain value (`explore/creates/tries/ExampleOrOut.java:42-53`) | partial | Spring and JAX-RS applications with request classes | S |
| An older Jackson's wording. (K, ?) `... from String "ag12cd": not a valid Integer value` | Exception | Not matched by `NumberInputs` (`explore/creates/text/NumberInputs.java:23-25`). Same fallback as the row above | partial | Applications on Jackson 2.9 and older | S |
| A `short` or `byte` sent the marker. (K) `Numeric value (1000003) out of range of Java short` | Exception, bytecode | The message quotes the marker, so the example or 1 follows. A database overflow is read too (`explore/record/Ran.java:28-30`, `explore/creates/tries/CreateTries.java:114-116`) | partial | Old schemas with SMALLINT columns mapped to `short` | S |
| A `BigDecimal` with too many digits for its column or its `@Digits` | Schema, bytecode, message | A number column too small gets 1 (`explore/creates/text/ColumnFits.java:44-46`, `explore/creates/reading/TooLong.java:55-59`). `@Digits` isn't read (`explore/declared/ConstraintLimits.java:24-39`) | partial | Money and rates | S |
| A `BigInteger` read by a JSON helper | Bytecode | `JsonTypes` lists `BigDecimal` but not `BigInteger`, so the type reads as text (`explore/nullkeys/JsonTypes.java:41-43`) | partial | Rare | S |
| `double`, `float` and their boxes | Document | Sent as a JSON number (`openapi/Field.java:58-62`) | covered | All | S |
| `boolean` and `Boolean` | Document | True on the first try where the document gives no example (`explore/creates/tries/FirstBodies.java:85-86`). Flipped once when a sentence blames the field (`explore/creates/tries/FailureChanges.java:116-119`). Set false after a failure reaching another system (`explore/creates/tries/GivenValues.java:36-44`) | covered | All | S |
| A flag kept as text, `"Y"` or `"N"`, `"1"` or `"0"` | Bytecode | The texts the failing method compares the field with are offered (`explore/nullkeys/TextComparisons.java:48-53`), but only after a fault with a frame. Otherwise the plain value is the run's date (`explore/creates/tries/FirstBody.java:50-53`) | partial | Old applications on CHAR(1) columns | S |
| `char` or `Character`. (K) Jackson takes a string of one character only | Bytecode | The marker has six characters. `JsonTypes` maps a primitive `char` to `integer` (`explore/nullkeys/JsonTypes.java:12-13`). The plain value is a date | missing | Old applications with one-letter codes | S |
| Text with a pattern, from the document or `@Pattern` | Document, bytecode | The pattern only chooses the example over the marker (`explore/creates/tries/FirstBodies.java:109-115`). A value outside the pattern is sent as it is (`explore/creates/allowed/AllowedValues.java:16-21, 77-79`) | partial | Codes, references, phone numbers | M |
| An enum by name, bound by Jackson. (K) `Cannot deserialize value of type 'a.Status' from String "ag12cd": not one of the values accepted for Enum class: [ACTIVE, CLOSED]` | Bytecode, exception | The document's enum where it lists one (`openapi/Nodes.java:73-76`). The field's Java type isn't read (`explore/declared/BodyProperties.java:51-61`). The list in the message isn't read: `LISTED` needs `one of [` (`openapi/errors/OfferedValues.java:31-32`), and only the response's text is read for offers (`explore/creates/tries/GivenValues.java:47`) | partial | Spring and JAX-RS applications with request classes | S |
| An enum by name, turned by the application's own `Enum.valueOf` | Bytecode | `EnumReads` finds the call (`explore/nullkeys/EnumReads.java:48-55`), and the constants are offered to a text field (`explore/creates/tries/TakenValues.java:20-26`), after a fault with a frame | covered | Applications that read a JSON tree by name | S |
| An enum by its position, sent as a number, as `values()[i]` reads it | Bytecode | The plain value 1 (`explore/creates/tries/FirstBody.java:44-45`). An index out of range is a server error the rules trust as a missing row (rules file lines 30-35) | partial | Old applications that store an enum's position | M |
| An enum by a code: `@JsonValue`, `@JsonCreator`, or a static `fromCode(int)` | Bytecode | [Reference data in code](../GLOSSARY.md#reference-data-in-code), read after a fault: a method the frames passed that filters `values()` by comparing a column with its parameter has the column's values sent (`explore/referencedata/LookupsAlong.java`), and `values()[n]` has each place sent (`EnumReads.byPlace`). A number field takes them when each is a number (`explore/creates/tries/TakenValues.java`). A loop, a `switch` in `fromCode`, a map built once, and `@JsonValue` and `@JsonCreator` aren't read yet | partial | Applications whose enums mirror database codes | M |
| A `UUID` | Document, bytecode | A UUID marker where the document's format is `uuid` (`explore/endpointsql/UniqueValueMarkers.java:54, 121-122`). (K) A `UUID` documented as text gets a text marker, which Jackson blocks, then the run's date | partial | Newer APIs keyed by UUIDs | S |
| A `LocalDate`, ISO | Document, bytecode | The run's date, as ISO, for the `date` format (`explore/creates/tries/FirstBodies.java:72-78`). A class field with no `@JsonFormat` sets the format (`explore/declared/BodyProperties.java:63-71`, `explore/creates/OperationCreates.java:78-84`) | covered | All | S |
| A `LocalDate` with `@JsonFormat(pattern = "dd/MM/yyyy")` | Bytecode | The pattern isn't read: the annotation only stops the ISO rule (`explore/declared/BodyProperties.java:25, 66-67`). An example in that pattern is followed (`explore/creates/tries/FirstBodies.java:74-75`) | partial | Applications with local date formats | S |
| `LocalDateTime`, `OffsetDateTime`, `ZonedDateTime`, `Instant` | Document | The marker is midnight with a `Z` (`explore/endpointsql/UniqueValueMarkers.java:40-41`). An example with a time is sent as it is, not moved to the run's date, as `patternOf` reads dates alone (`explore/endpointsql/SentDates.java:73-79`). (K, ?) Jackson accepts a `Z` on a `LocalDateTime` unless it is strict | partial | All | S |
| `LocalTime`, `OffsetTime` | Document, bytecode | Neither `time` nor `partial-time` is a typed format (`openapi/Nodes.java:18`). The field gets a text marker, then the run's date | missing | Scheduling and booking applications | S |
| `Duration`, `Period`. (K) ISO forms such as `PT15M` and `P1D` | Bytecode, document | Nothing | missing | Scheduling, billing periods | S |
| `YearMonth`, `MonthDay`. (K) `2026-12`, `--12-14` | Bytecode, message | A month-and-day pattern a sentence quotes (`explore/creates/text/PatternDates.java:24, 35-42`) | partial | Card expiry, recurring dates | S |
| `java.util.Date`, `Calendar`, `java.sql.Date`, `Timestamp`. (K) Jackson takes ISO or a number of milliseconds | Bytecode, document | The run's date where the document gives a date format | partial | Old applications | S |
| A date written in a pattern another field of the body holds (`dateFormat`, `locale`) | Message, body | `PatternDates` (`explore/creates/text/PatternDates.java:35-42`), a parameter the message says the field needs (`explore/creates/CreateRequests.java:61-70`), each date written in the body's pattern (`explore/endpointsql/SentDates.java:52-58`) | covered | Fineract and applications like it | S |
| A `Locale` | Document | The example another operation gives the same name (`explore/creates/DocumentExamples.java:26-29`). (K) A marker is a valid `Locale`, so the failure comes later and further from the field | partial | Applications with translated text | S |
| A `Currency`, or a currency code checked against ISO 4217 | Rows, bytecode | Nothing sends a real code. A marker cut to three characters is still not one (`explore/creates/tries/CreateTries.java:118-122`). The rules strike the value on a server error (rules file lines 37-43) | missing | Money, payments, banking | S |
| `byte[]` as Base64. (K) Jackson blocks text whose length isn't a multiple of four | Document (`format: byte`), bytecode | `byte` and `binary` aren't typed formats (`openapi/Nodes.java:18`) | missing | Attachments, signatures | S |

## 2. Shapes

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| A list of numbers or text. `"groupMembers": [1000003]` | Document | An array holds its item's shape, named for the array (`openapi/BodyShapes.java:61-62`) | covered | All | S |
| A list the document gives as text. A JSON helper throws `Not a JSON Array` | Bytecode, frames | The name up the fault's frames, read as a list (`explore/nullkeys/NullKeys.java:80-92`), sent as its first item (`explore/creates/tries/lists/ListItems.java:25-37`) | covered | Applications that read a JSON tree by name | S |
| The same, bound by Jackson. (K) `Cannot deserialize value of type 'java.util.ArrayList<java.lang.Long>' from String value` | Exception, bytecode | Nothing reads the shape from Jackson's message | missing | Spring and JAX-RS request classes | S |
| A list the code takes as one value. (K) `Cannot deserialize value of type 'java.lang.Long' from Array value` | Exception | Nothing. The reverse case, one value accepted as a list, works as the explorer sends lists (`lending:offices/Centers.java`) | missing | Documents generated from other classes than the code reads | S |
| A list that must hold a count of items. `"must contain exactly 6 allocation rules"` | Message | `ListCount` (`explore/creates/tries/lists/ListCount.java:15-29`), `GrownLists` (`explore/creates/tries/lists/GrownLists.java:54-62`) | covered | Fineract and applications like it | S |
| A list that must not be empty: `@NotEmpty`, `@Size(min = 1)` on a collection, or a check in code | Bytecode | A size is read only on text (`explore/declared/ConstraintLimits.java:14-15`, `explore/declared/BodyProperties.java:57`). A list or object with no example is left out (`explore/creates/tries/FirstBodies.java:24`) | missing | Orders with lines, any batch request | S |
| A `Set` whose items must differ | Bytecode | A whole number counts up; any other value repeats the first item's (`explore/creates/tries/lists/GrownLists.java:73-81`) | partial | Tags, roles | S |
| A Java array, `Long[]` | Bytecode | Read as a list (`explore/nullkeys/JsonTypes.java:25-27`) | covered | All | S |
| A list of objects | Document, exception | Item fields are named `list.field`. An object is left out until a failure names it (`explore/creates/tries/FirstBodies.java:24`), then its fields are added (`explore/creates/tries/FailureChanges.java:75-85`) | partial | Orders, schedules, allocations | M |
| A nested object | Document, bytecode | Four objects deep at most (`openapi/BodyShapes.java:22`). The code's required fields count only at the top level (`explore/creates/allowed/CheckedRequired.java:39`). Other documented values are tried only at the top level (`explore/creates/tries/OtherValues.java:71`) | partial | All | M |
| A `Map<String, X>`, `additionalProperties` in the document | Document, rows, bytecode | An object without properties has an empty shape, which is left out (`openapi/Shapes.java:47-53`). The keys a table's rows hold aren't read (`lending:runs/CreatesOnLending.java:41`) | missing | Settings, metadata, webhooks | M |
| An `Optional<T>`. (K) Jackson's `Jdk8Module` reads it as `T` | Bytecode | As for `T` | covered | Newer applications | S |
| A generic item class, `List<ItemRequest>` | Bytecode (the field's Signature attribute) | Only the field's descriptor is read, so an item class's constraints are lost (`explore/declared/BodyProperties.java:32-42`) | missing | All request classes with lists | M |
| A polymorphic body: `@JsonTypeInfo`, `oneOf`, a discriminator. (K) `InvalidTypeIdException: Could not resolve type id 'x' as a subtype of ...: known type ids = [CARD, BANK]` | Document, bytecode, exception | Only `allOf` is merged (`openapi/BodyShapes.java:49-50`) | missing | Payments, notifications, events | M |
| A wrapped root value, `{"loan": {...}}`. (K) `Root name 'x' does not match expected ('Loan')` | Bytecode, exception | Nothing | missing | Old Jackson and JAXB-style APIs | S |
| A body the document gives as one string that the code reads as an object | Status | A 400 or 5xx to a single value, or a 415 to no body, opens a JSON object (`openapi/Operation.java:68-77`) | covered | Fineract and JAX-RS applications reading `String` bodies | S |
| `@JsonUnwrapped` | Bytecode | Fields are named as the class declares them, not flattened (`explore/declared/BodyProperties.java:44-49`) | partial | Shared address or money classes | S |
| A field named by its path with indexes in an error: `items[0].quantity` | Message | Indexes are dropped for future and past dates (`explore/creates/text/GivenDates.java:78-85`). A name is matched by its last part (`explore/creates/CreateRequests.java:76-82`) | partial | Bean Validation on lists | S |

## 3. JSON readers and how each fails

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| Jackson `InvalidFormatException`: a value and the Java type it should be | Exception | Read for numbers only (`explore/creates/text/NumberInputs.java:23-25`) | partial | Spring and JAX-RS | S |
| Jackson `MismatchedInputException`: an object, list or scalar where another shape goes | Exception | Nothing reads the expected shape | missing | Spring and JAX-RS | S |
| Jackson `UnrecognizedPropertyException`: `Unrecognized field "legacyFee"` | Exception, message | The field is left out (`openapi/errors/Mentions.java:22-27`, `explore/creates/text/FailureText.java:82-86`) | covered | Applications that fail on unknown properties | S |
| The code checks each key of the request against a set of the parameters it supports, and rejects the request, naming the key or not | Comparison | The set the comparisons show is the fields the code takes; each field sent that it lacks is a `not` rule, and is left out on the next try (`explore/comparisons/AcceptedNames.java`); a message saying a field "is not supported" is read only when no comparison shows it | covered | Applications that check their own parameters | S |
| Jackson `InvalidTypeIdException` | Exception | Nothing | missing | Polymorphic bodies | M |
| Jackson `JsonParseException` | Exception | Listed in the rules for a value the application should check (rules file lines 37-43). The explorer writes valid JSON, so a parse error means the application parsed text itself | covered | Rare | S |
| (K, ?) `Missing required creator property 'x'`, or a Kotlin class's `missing (therefore NULL) value for creator parameter x` | Exception | A named field not sent is added (`explore/creates/tries/FailureChanges.java:55-56`), if the sentence splitter finds the name | partial | Immutable request classes, Kotlin | S |
| (K) Jackson's reference chain: `(through reference chain: a.Order["lines"]->java.util.ArrayList[0]->a.Line["qty"])` | Exception | Not parsed. A name may still be found as a word | partial | Spring and JAX-RS | S |
| (K) Gson's `JsonSyntaxException: Expected BEGIN_OBJECT but was STRING at line 1 column 12 path $.amount` | Exception | Nothing reads the path or the shape | missing | Applications on Gson | S |
| Gson's `NumberFormatException` inside `JsonSyntaxException` | Exception | The causes' text is read (`explore/creates/text/NumberInputs.java:51-59`) | covered | Applications on Gson | S |
| Gson leaves a missing field null, and the code throws `NullPointerException` | Exception, bytecode | `FaultNullKeys` (`explore/creates/faults/FaultNullKeys.java:37-50`) | covered | Applications on Gson | S |
| An application's helper reading a `JsonElement` by name, as Fineract's `FromJsonHelper` does | Bytecode, message | `NullKeys` (`explore/nullkeys/NullKeys.java:46-71`), `JsonTypes` (`explore/nullkeys/JsonTypes.java:24-37`), `NumberInputs.named` for "is invalid integer value" (`explore/creates/text/NumberInputs.java:26-44`) | covered | Fineract and applications like it | S |
| (K, ?) org.json's `JSONObject["x"] not found.`, `is not a number.`, `is not a JSONArray.` | Exception | Double quotes become single (`explore/creates/text/FailureText.java:77-79`), so the name may be read as a word. The kind of value isn't read | partial | Small and old services | S |
| (K) JSON-B and Yasson's `JsonbException: Unable to deserialize property 'x' because of: ...` | Exception | A `NumberFormatException` among the causes is read. Other kinds aren't | partial | Jakarta EE applications | S |
| An XML body (JAXB) | Document | Only JSON and form bodies are sent (`openapi/Operation.java:137-142`) | missing | Old SOAP-era and JAX-RS services | M |
| A map read by name, `body.get("x")`, then cast | Bytecode, exception | `Origins` reads `get("name")` as a read by that name (`explore/validators/Origins.java:25-29`). A `ClassCastException` strikes the value (rules file lines 37-43) | partial | Hand-written handlers | S |
| A servlet's `request.getParameter("x")`, then parsed | Bytecode, exception | Parameter names (`explore/nullkeys/ParameterNames.java:20-21`), comparisons (`explore/nullkeys/TextComparisons.java:32-44`), numbers as above | covered | Servlets, Struts 1 | S |

## 4. Annotations that set a field's rules or name

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| Bean Validation `@NotNull`, `@NotBlank`, `@NotEmpty` | Bytecode | Required, and a length of one for text (`explore/declared/ConstraintLimits.java:20, 27-28`) | covered | Spring and JAX-RS | S |
| `@Size`, `@Length` on text | Bytecode | Lengths (`explore/declared/ConstraintLimits.java:25-26, 65-67`) | covered | All | S |
| `@Min`, `@Max`, `@Range`, `@DecimalMin`, `@DecimalMax`, `@Positive` and its kin | Bytecode | Bounds, exclusive where the annotation says (`explore/declared/ConstraintLimits.java:29-37, 69-73`) | covered | All | S |
| `@Pattern` | Bytecode | Kept as a pattern (`explore/declared/ConstraintLimits.java:38`), but a value isn't made to fit (`explore/creates/allowed/AllowedValues.java:77-79`) | partial | Codes, references | M |
| `@Digits`. (K) `numeric value out of bounds (<5 digits>.<2 digits> expected)` | Bytecode, message | Nothing | missing | Money | S |
| `@Email` | Bytecode | Not read from the class. The document's `email` format gives an email marker (`explore/endpointsql/UniqueValueMarkers.java:55`) | partial | Users, contacts | S |
| `@Past`, `@Future`, `@PastOrPresent`, `@FutureOrPresent` | Bytecode, message | Not read from the class. The message "must be a future date" sets a week ahead or behind (`explore/creates/text/GivenDates.java:27-28, 45-51`). (K) "must be a date in the present or in the future" isn't matched | partial | Bookings, birth dates | S |
| `@AssertTrue`, `@AssertFalse` | Bytecode | Nothing, though a flag starts true (`explore/creates/tries/FirstBodies.java:85-86`) | missing | Terms accepted, consents | S |
| Validation groups, `@Validated(Create.class)` | Bytecode | Every constraint is read, whatever its group (`explore/declared/BodyProperties.java:51-61`) | partial | Spring applications sharing a class for create and update | S |
| A custom constraint, such as `@ValidCurrency`, with its own validator class | Bytecode | Only javax, jakarta and Hibernate Validator's packages are read (`explore/declared/ConstraintLimits.java:18-19`) | missing | Most mature Spring applications | M |
| A constraint on the class, across its fields, such as `@ValidDateRange` | Bytecode | Nothing | missing | Date ranges, matching passwords | M |
| A constraint on a getter or a constructor parameter | Bytecode | Only fields are read (`explore/declared/BodyProperties.java:32-42`) | partial | Immutable classes | S |
| `@Valid` on a nested object or list | Bytecode | Only the body's class and its superclasses (`explore/declared/BodyProperties.java:34-40`) | missing | Orders with lines | M |
| Which class holds the body | Bytecode, document | A JAX-RS method's body parameter (`explore/declared/ResourceBodies.java:37-43, 56-69`), else a class of the schema's name holding half the fields (`explore/declared/BodyConstraints.java:83-93`). A Spring `@RequestBody` parameter isn't read | partial | Spring applications | S |
| Jackson `@JsonProperty("name")`, Gson `@SerializedName` | Bytecode | The name a field is sent by (`explore/declared/BodyProperties.java:20-21, 44-49`) | covered | All | S |
| `@JsonProperty(required = true)` | Bytecode | Only `value` is read (`explore/declared/BodyProperties.java:45-46`) | missing | Spring applications | S |
| `@JsonAlias` | Bytecode | Nothing. The document gives the main name, so the effect is small | missing | Renamed fields | S |
| `@JsonIgnore`, `access = READ_ONLY`, the document's `readOnly` | Bytecode, document | Nothing reads `readOnly` (`openapi/Nodes.java:16-18`). A read-only property is sent, which some applications block | missing | Ids, totals, audit fields | S |
| `@JsonFormat(pattern, shape, timezone)` | Bytecode | Only stops the ISO rule (`explore/declared/BodyProperties.java:25, 66-67`) | partial | Dates, enums as numbers | S |
| `@JsonInclude` | Bytecode | Affects responses only | n/a | All | S |
| `@JsonUnwrapped` | Bytecode | See shapes | partial | Shared value classes | S |
| `@JsonIgnoreProperties(ignoreUnknown = false)`, the default | Exception | An unrecognized field is left out (`openapi/errors/Mentions.java:22-27`) | covered | All | S |
| `@JsonCreator`, `@ConstructorProperties` | Bytecode | The constructor's names and annotations aren't read (`explore/declared/BodyProperties.java:32-42`) | partial | Immutable classes, records | S |
| `@JsonTypeInfo`, `@JsonSubTypes` | Bytecode | Nothing | missing | Polymorphic bodies | M |
| `@JsonValue` or `@JsonCreator` on an enum | Bytecode | Nothing | missing | Coded enums | M |
| JAX-RS `@QueryParam`, `@PathParam`, `@FormParam`, `@HeaderParam` | Bytecode | The name a parameter is bound by (`explore/nullkeys/ParameterNames.java:20-21`). A parameter with one of these isn't the body (`explore/declared/ResourceBodies.java:63-69`) | covered | JAX-RS | S |
| JAX-RS `@DefaultValue` | Bytecode | Nothing | missing | JAX-RS | S |
| JAX-RS `@BeanParam` | Bytecode | The bean's own `@QueryParam` fields aren't read, only a method's parameters (`explore/nullkeys/ParameterNames.java:27-34`) | partial | JAX-RS | S |
| JAX-RS `@CookieParam`, `@MatrixParam` | Bytecode, document | Nothing | missing | Rare | S |
| Spring `@RequestParam`, `@PathVariable`, `@RequestHeader` | Bytecode, document | The bound name (`explore/nullkeys/ParameterNames.java:20-21`). `required` and `defaultValue` come from the document | covered | Spring | S |
| Spring `@ModelAttribute`, a form bound to a class | Bytecode | The class's constraints only by the schema's name (`explore/declared/BodyConstraints.java:83-93`) | partial | Spring MVC pages | S |
| Spring `@DateTimeFormat(pattern = "dd/MM/yyyy")` | Bytecode, message | Not read from the class. The message's pattern is read for routes, not for creates (`openapi/errors/OfferedValues.java:85-97`, used at `explore/struck/StruckValues.java:51`) | partial | Spring MVC forms | S |
| Spring `@NumberFormat`. (K) `#,##0.00` or a percent | Bytecode | Nothing | missing | Spring MVC forms | S |
| Spring `@CookieValue`, `@RequestPart` | Bytecode | Nothing | missing | Uploads, sessions | S |
| (K) A Spring `Converter`, a `PropertyEditor` in `@InitBinder` | Bytecode | Nothing | missing | Old Spring MVC | M |
| OpenAPI `required`, `requiredMode` | Document | Required (`openapi/BodyShapes.java:105-126`) | covered | All | S |
| OpenAPI `enum`, from `allowableValues` | Document | The closed set (`openapi/Nodes.java:72-76`) | covered | All | S |
| OpenAPI `example`, `default`, `x-example` | Document | The first value (`openapi/Nodes.java:60-70`), borrowed by name across operations (`explore/creates/DocumentExamples.java:26-29`) | covered | All | S |
| OpenAPI `format`: `date`, `date-time`, `uuid`, `email` | Document | Typed (`openapi/Nodes.java:18, 47-52`). `time`, `byte`, `binary`, `int64` aren't | partial | All | S |
| OpenAPI `minimum`, `maximum`, `minLength`, `maxLength`, `pattern` | Document | Limits (`openapi/Nodes.java:16-17, 78-84`), applied by `AllowedValues` (`explore/creates/allowed/AllowedValues.java:57-66`) | covered | All | S |
| OpenAPI 3.1 type lists, `["integer", "null"]` | Document | The first type besides null (`openapi/Nodes.java:54-58`) | covered | Newer documents | S |
| OpenAPI `oneOf`, `anyOf`, `discriminator` | Document | Nothing (`openapi/BodyShapes.java:44-53`) | missing | Polymorphic bodies | M |

## 5. Exceptions and messages a value causes

### In the framework and the JDK

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| `NumberFormatException` | Exception | Sent 1 (`explore/creates/text/NumberInputs.java:51-59`) | covered | All | S |
| `DateTimeParseException: Text 'ag12cd' could not be parsed at index 0` | Exception, bytecode | The quoted value sends the example (`explore/creates/tries/ExampleOrOut.java:33-46`). The pattern the code parses with isn't read from the parse call | partial | All | S |
| (K) `java.text.ParseException: Unparseable date: "ag12cd"` | Exception, bytecode | As above. Listed in the rules for a value the application should check (rules file lines 37-43) | partial | Old applications on `SimpleDateFormat` | S |
| `IllegalArgumentException: No enum constant a.b.Status.ag12cd` | Exception, bytecode | The constants of an enum read by `valueOf` near the frame (`explore/nullkeys/CodeValues.java:46-59`). The enum's class in the message isn't read directly, so a `valueOf` inside a library is missed | partial | All | S |
| `ConstraintViolationException`, method or entity validation. `create.arg0.name: must not be blank` | Exception | The path form is read for future and past dates (`explore/creates/text/GivenDates.java:27-28`) and lengths (`openapi/errors/Rejections.java:28-31`) | partial | Spring `@Validated` services, JPA | S |
| `MethodArgumentNotValidException` | Response, exception | Spring's `field` key (`openapi/errors/ErrorEntries.java:21-22`), bounds (`openapi/errors/OfferedValues.java:41-49`), lengths (`openapi/errors/Rejections.java:28-31`). (K) Spring Boot hides binding errors by default, so the details are only in the exception, cut at 500 characters (`agent:requests/ThrownLines.java:12`) | partial | Spring Boot | S |
| (K) `BindException`, a form: `Failed to convert property value of type 'java.lang.String' to required type 'java.time.LocalDate' for property 'birthDate'` | Exception | Only a nested `NumberFormatException` is read. The property and its type aren't | partial | Spring MVC forms | S |
| `HttpMessageNotReadableException`, wrapping Jackson | Exception | As the Jackson rows | partial | Spring | S |
| (K) `MissingServletRequestParameterException: Required request parameter 'x' for method parameter type Long is not present` | Exception | The name is added as required (`explore/creates/tries/FailureChanges.java:55-56`). The type isn't read | partial | Spring | S |
| (K) `MethodArgumentTypeMismatchException: Failed to convert value of type 'java.lang.String' to required type 'java.util.UUID'` | Exception | Numbers only, through the nested message | partial | Spring | S |
| A 415 for a body type the handler doesn't take | Status | A 415 to no body opens a JSON object (`openapi/Operation.java:75-77`). A JSON body where the handler takes a form isn't handled | partial | Mixed form and JSON applications | S |
| (K) Struts 2 conversion errors: `Invalid field value for field "age".` | Page | The page's errors aren't thrown, so the agent records nothing. (?) Forms go through the routes, not the creates' tries (`explore/routes/PageReader.java:83-90`) | missing | Struts 2 | M |
| (K) Struts 1 and Commons Validator rules in `validation.xml`: `required`, `mask`, `intRange`, `date` | Configuration file | Nothing | missing | Struts 1 | M |
| JPA `EntityNotFoundException`, Spring's `EmptyResultDataAccessException`, `NoResultException` | Exception, SQL | Each lookup that found no row is trusted (rules file lines 30-35), then the SQL's lookup asks for a row (`explore/creates/tries/LookupChanges.java:71-98`) | covered | JPA applications | S |
| (K) Hibernate's `PropertyValueException: not-null property references a null or transient value : a.Client.name` | Exception | The entity's property isn't tied to the body's field | missing | JPA applications | S |
| `NullPointerException`, with or without the JDK's helpful message | Exception, bytecode | `FaultNullKeys` and `NullKeys` (`explore/creates/faults/FaultNullKeys.java:37-50`, `explore/nullkeys/Instructions.java:23`) | covered | All | S |
| `ClassCastException` from a value read as another type | Exception | The value is struck (rules file lines 37-43). The type it should be isn't read | partial | Hand-written handlers | S |
| `ArithmeticException`, a division by zero | Exception, SQL | Reported, with a test expecting a 2xx (rules file lines 17-22, `explore/servererrors/CauseRule.java:24-25`) | covered | Reports, rates | S |
| `IndexOutOfBoundsException` from a value used as an index | Exception | Trusted as a missing row (rules file lines 30-35) | partial | Position-coded enums, list lookups | S |
| A failed connection to another system | Exception | Each flag sent true is sent false (`explore/creates/text/OtherSystems.java:13-25`, `explore/creates/tries/GivenValues.java:36-44`) | covered | Mail, credit checks | S |
| An application that catches an exception and writes its own 400 | Response | Only the response's text is read: the agent records exceptions at the framework's handlers (`agent:start/RouteHooks.java:50-61`) | partial | Applications with hand-written error handling | M |

### In the database

The stand-in is H2 in the real database's mode, so the explorer meets H2's error codes. The agent records
`getErrorCode()` (`agent:jdbc/SqlErrors.java:9-12`), and the explorer compares it with H2's numbers
(`explore/record/Ran.java:27-45`). Another database's codes matter only where the explorer runs against a real one.

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| A unique key broken. H2 23505 | SQL, schema | A fresh marker for the field (`explore/creates/reading/Clashes.java:25-32`) | covered | All | S |
| (K) The same on Postgres (SQL state 23505, error code 0), Oracle (ORA-00001), SQL Server (2627, 2601) and MySQL (1062) | SQL | H2's number only (`explore/record/Ran.java:37-40`) | missing | A run on a real database | S |
| A foreign key's parent missing. H2 23506 | SQL, schema | A lookup that found no row (`explore/creates/reading/MissingParents.java:27-38`) | covered | JPA applications that insert without reading | S |
| (K) The same on Postgres (state 23503), Oracle (ORA-02291), SQL Server (547) and MySQL (1452) | SQL | H2's number only (`explore/record/Ran.java:42-45`) | missing | A run on a real database | S |
| A NOT NULL column left empty. H2 23502, `NULL not allowed for column "NAME"`. (K) Oracle ORA-01400, SQL Server 515, MySQL 1048 | SQL, schema | Nothing reads code 23502 | missing | All, wherever the document marks a field optional | S |
| A CHECK constraint. H2 23513. (K) Oracle ORA-02290, SQL Server 547, MySQL 3819 | SQL, schema | Nothing | missing | Status and type columns | M |
| A value too long for a text column. H2 22001 | SQL, schema | Cut to the column's size (`explore/creates/reading/TooLong.java:37-46`, `explore/creates/text/ColumnFits.java:38-48`) | covered | All | S |
| A number out of a column's range. H2 22003 or 22004 | SQL | Sent 1 (`explore/creates/reading/TooLong.java:48-53`, `explore/creates/tries/CreateTries.java:113-116`) | covered | All | S |
| A data conversion error. H2 22018, `Data conversion error converting "ag12cd"` | SQL, exception | The quoted marker sends the example (`explore/creates/tries/ExampleOrOut.java:33-46`). The column's type isn't used | partial | Text fields reaching number columns | S |
| An invalid date or time. H2 22007 | SQL, exception | As above | partial | Dates kept as text | S |
| A division by zero in SQL. H2 22012 | SQL, exception | Reported (rules file lines 17-22) | covered | Reports | S |
| A value that reached the SQL's text, not a bound parameter | SQL | Reported (rules file lines 4-9) | covered | Old applications building SQL as text | S |

## 6. Rules across fields and rows

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| A field needed with another: "`transactionDate` requires a `dateFormat` parameter" | Message | The parameter is added (`explore/creates/CreateRequests.java:61-70`) | covered | Fineract and applications like it | S |
| Fields that exclude each other: "`fullname` cannot also be provided when `firstname` is populated" | Message | The first named is left out (`explore/creates/text/NotTakenFields.java:13-28`) | covered | All | S |
| A field taken only for one value of another: "supported only for semi-monthly repayment frequency" | Message, bytecode | The field is left out (`openapi/errors/Mentions.java:25-26`). The value of the other field that allows it isn't tried | partial | Products with options | M |
| A type field choosing which ids apply, such as a transfer type and the two accounts' types | Bytecode, rows | Nothing ([rules across fields](explorer-plan.md#how-a-fields-value-is-chosen)) | missing | Banking, accounting | L |
| A discriminator choosing the body's shape | Document, bytecode | Nothing | missing | Payments, events | M |
| Dates in order within the body: an end after a start | Message, bytecode | A week after the run's date for a field a sentence blames that holds the run's date (`explore/creates/tries/FailureChanges.java:87-100`, `explore/creates/tries/FirstBody.java:144-149`) | partial | Bookings, contracts, loans | S |
| A date after a row's date: after the client's activation, after an accounting closure | Rows, bytecode | Every date is the run's date, later than any row made before (`explore/creates/tries/FirstBodies.java:18-20`). A date that must also be in the past isn't handled | partial | Accounting, loans | M |
| A date within a range a message gives | Message | The middle of the range (`explore/creates/text/GivenDates.java:55-67`) | covered | All | S |
| A value a rule expects that the error gives among its arguments | Comparisons | the code's comparisons, through the getter a persistence library wove (`ComparedField`) | covered | Fineract-style errors, whose arguments are the values sent, not the one expected | S |
| A count of items fixed by a message | Message | `ListCount` (`explore/creates/tries/lists/ListCount.java:21-30`) | covered | Allocations | S |
| A count of items fixed by the code, `list.size() != 6` | Bytecode | Nothing | missing | Allocations, schedules | S |
| (K) A sum that must match: allocations summing to 100, lines summing to a total | Bytecode, message | Nothing | missing | Orders, splits, payments | M |
| Two fields that must differ: a debit and a credit account | Bytecode, message | Markers differ, but two fields given a row may get the same row | missing | Accounting, transfers | S |
| (K) Two fields that must match: two currencies, a password and its confirmation | Bytecode, message | Nothing | missing | Payments, user sign-up | S |
| A row in a state: an active account, an approved loan | Bytecode, rows | The row's commands through the API (`explore/creates/states/ActionStates.java:32`), else SQL on the column the guard reads (`explore/creates/states/GuardStates.java:30`), and embedded objects filled (`explore/creates/states/EmbeddedStates.java:24`) | partial | All with workflows | M |
| A row in a join table: a client among a group's members | SQL, rows | Nothing | missing | Membership, roles | M |
| A value unique for its parent, a key of two columns | SQL, schema | A fresh marker, the column alone or with others (`explore/creates/reading/Clashes.java:25-32`) | covered | All | S |
| A value that must be new, checked by a lookup first | SQL | The marker is kept (`explore/creates/tries/LookupChanges.java:88-98`) | covered | All | S |
| A value among rows loaded and checked in Java, `codes.contains(x)` | Bytecode, rows | Nothing ([the explorer's plan](explorer-plan.md#how-a-fields-value-is-chosen)) | missing | Code tables, settings | M |
| A value bounded by a parent row's columns: a deposit's period within its product's terms | Bytecode, rows | Nothing | missing | Products and accounts | L |
| A flag that sends the request to another system | Exception | Set false (`explore/creates/tries/GivenValues.java:36-44`) | covered | Mail, credit checks | S |
| A setting kept in a configuration row | Bytecode, rows | Nothing finds the setting's row when the read binds no value | missing | Feature switches | M |

## 7. Where the values go

| Case | Evidence | Today | Status | Likely on | Size |
|---|---|---|---|---|---|
| A JSON body | Document | `openapi/Operation.java:144-149` | covered | All | S |
| A form body | Document | `openapi/Operation.java:135-149`, `openapi/Shapes.java:55-60` | covered | Old applications, Spring MVC | S |
| The query | Document | `openapi/Operation.java:120-122`. Query parameters are fields of the create (`explore/creates/OperationCreates.java:64-74`) | covered | All | S |
| The path | Rows | Values from rows made (`explore/creates/OperationCreates.java:95-96`) | covered | All | S |
| Headers | Document | Sent (`openapi/Operation.java:123-124`), but headers the client sets are left out (`openapi/Operations.java:26-27`) | partial | Tenants, languages, versions | S |
| Cookies | Document | Left out (`openapi/Operations.java:17-19`) | missing | Rare in APIs | S |
| A multipart body | Document | An operation that takes only an upload is left out (`openapi/ApiDocument.java:87`, `openapi/Operations.java:60-67`) | missing | Imports, documents, images | M |
| Matrix parameters | Document | Nothing | missing | Rare | S |
| An XML body | Document | Nothing | missing | Older services | M |
| A body for a route no document describes | Agent's routes | Property names the agent recorded, each sent as text (`openapi/RegisteredOperations.java:15-22`) | partial | Applications without a document | M |
| A form on a page | Page | Read by the routes (`explore/routes/PageReader.java:83-90`), not by the creates' tries | partial | Struts, JSP applications | M |

## The general rules the grids suggest

Many rows above are the same rule with a different source. Each rule below replaces several special cases with one
table of data and one piece of code.

### 1. One table from a Java type to its values

The explorer holds four separate views of a value's type:

- `JsonTypes`, from a JVM type to a JSON type (`explore/nullkeys/JsonTypes.java:12-50`);
- `FirstBody.plain`, a plain value by document type (`explore/creates/tries/FirstBody.java:42-68`);
- `UniqueValueMarkers.BY_TYPE`, a marker's kind (`explore/endpointsql/UniqueValueMarkers.java:48-57`);
- `BodyProperties.ISO_DATES`, the date classes (`explore/declared/BodyProperties.java:23-24`).

They differ: `char` is a number in one, `BigInteger` is text in one, and a UUID documented as text gets a date. One
table, keyed by the Java type, would hold for each type:

| Column | Example for `java.util.UUID` | Example for `java.time.LocalTime` |
|---|---|---|
| The JSON shape | string | string |
| A marker that fits the type | a UUID made from the marker's number | a time made from the marker's number |
| A plain value | a fixed UUID | `12:00:00` |
| The document formats that mean this type | `uuid` | `time`, `partial-time` |

Every reader that finds a type, from bytecode, the document or a message, then sets the field's type, and the table
decides the value. The rows for `char`, `UUID`, the java.time types, `Currency`, `Locale`, `byte[]` and `BigInteger`
all become rows of this table.

### 2. One table of messages that quote a value and name a type

`NumberInputs` reads two messages that quote a value and name `Long` or `BigDecimal`. The same shape covers most
of the exceptions grid:

| Source | The message's parts |
|---|---|
| The JDK | `For input string: "<value>"` (a number) |
| Jackson | `Cannot deserialize value of type '<type>' from String "<value>"`, `not one of the values accepted for Enum class: [<set>]` |
| Spring | `Failed to convert value of type '...' to required type '<type>'`, `for property '<field>'` |
| Gson | `Expected <shape> but was <shape> at ... path $.<path>` |
| org.json | `JSONObject["<field>"] is not a <type>` |
| The JDK's enums | `No enum constant <type>.<value>` |

The rule: a message quoting a value sent, with the Java type it names, sets that field's type. A closed set in the
message sets the field's allowed values. A path in the message names the field. Then the type table above chooses
the value. Each row is a pattern with named groups, kept as data and tested on two wordings, as
[the explorer learns from the SQL a request caused before a response's wording](decisions/0110-the-explorer-learns-from-the-sql-a-request-caused-before-a-responses-wording-and-each-wording-rule-is-tested-on-two-response-formats.md)
asks.

### 3. Read the body's class before the first try

`BodyProperties` already reads the body's class for constraints. The same pass could give each field:

- its Java type, and through the Signature attribute, a list's item class;
- an enum's constants, or its codes where `@JsonValue` marks a method;
- the pattern of `@JsonFormat` or `@DateTimeFormat`;
- `@JsonProperty(required = true)`, read-only access, `@JsonTypeInfo` subtypes;
- the constraints of nested `@Valid` classes, and of custom constraints whose validator class can be read as
  `CodedChecks` reads a validator (`explore/validators/CodedChecks.java:10-52`).

This turns many message rows into bytecode rows, as the person's order asks. It needs the body's class for a Spring
handler too, which the agent's routes record already holds.

### 4. One table of database error codes by kind

`Ran` holds four of H2's numbers (`explore/record/Ran.java:27-45`). A table of codes by database and kind (unique,
parent missing, not null, check, too long, out of range, conversion, date and time, division by zero) adds the two
missing kinds and every database at once. A NOT NULL failure then makes its column's field required, through the
marker mapping of fields to columns. A CHECK failure reads the check's expression from the stand-in's catalog, which
often holds a closed set.

### 5. One parser for a field's path

A field's path arrives in six forms: Bean Validation's `a.b[0].c`, Spring's `field`, Jackson's reference chain,
Gson's `$.a.b`, RFC 7807's `pointer`, and a word in a sentence. Today each reader matches its own
(`explore/creates/text/GivenDates.java:78-85`, `explore/creates/CreateRequests.java:76-82`,
`openapi/errors/ErrorEntries.java:21-22`). One parser would give every reader the same field.

### 6. Closed sets meet in one place

A closed set can come from the document's enum, the field's enum type, `Enum.valueOf`, text comparisons, a message's
list, a CHECK constraint or a parent table's keys. `AllowedValues` holds only the document's set or the code's
(`explore/creates/OperationCreates.java:82`). [The explorer's plan](explorer-plan.md#how-a-fields-value-is-chosen)
already describes their intersection, and the grids add three more sources to it.

### Which evidence decides first

The person's order is:

1. **Bytecode:** types, validator chains, closed sets.
2. **Prerequisites:** rows and states made through the API, as
   [a create's prerequisites are made through the application's API](decisions/0117-a-creates-prerequisites-are-made-through-the-applications-api-where-it-has-a-request-for-them-and-with-sql-kept-in-the-reference-data-only-where-it-has-none.md)
   sets out.
3. **Messages,** last.

A field's name is a low-weight first guess only. The grids fit that order with two notes:

- The SQL and the schema are as firm as the bytecode for a value's column. The maintainers settled that the three
  rank together, and the API document's schema below them, as nothing enforces it (see [the bytecode, the SQL a
  request ran and the database schema rank together](decisions/0120-the-bytecode-the-sql-a-request-ran-and-the-database-schema-rank-together-as-a-fields-firmest-evidence-and-the-api-documents-schema-ranks-below-them.md)).
- A message that quotes a value and names a Java type (rule 2) is firmer than a message's words. The message was
  written by the framework from the type, so the type in it is the code's. It could rank just below the bytecode.

## The ten cases most likely to matter on other applications

1. **The Java type of each field of a Jackson-bound class** (rule 3, grid 1). Most Spring and JAX-RS applications
   bind a class. Fineract reads a JSON tree instead, so the explorer rarely needed the class's types. Enums, UUIDs,
   java.time types and `char` all fail today on a marker, then on the run's date.
2. **Jackson's messages as one table** (rule 2). The primitive `int` wording, older Jackson wording and the enum's
   list of accepted values are each missed today. Every Jackson-bound application meets them on its first try.
3. **The body's class for a Spring `@RequestBody`.** Bean Validation is read only on a JAX-RS method's body or a
   class found by the schema's name. A Spring application with a hand-written document, or none, gets none of its
   constraints.
4. **NOT NULL from the database** (grid 5). Every application with a document that marks fewer fields required than
   its schema meets this. The column and the field are already linked by the markers.
5. **The plain value of a text field.** The run's date goes to every text field that falls back, a currency or a code
   included. A plain value by type, from rule 1, removes a class of wrong tries the review already saw.
6. **Bean Validation's missing constraints:** `@Email`, `@Digits`, `@Past` and its kin, `@AssertTrue`, groups,
   getters, nested `@Valid`, custom constraints. These are the common annotations of Spring applications.
7. **Polymorphic bodies:** `oneOf`, discriminators, `@JsonTypeInfo`. A payments or notifications API can't get past
   its first try without a subtype, and nothing reads them.
8. **Lists that must not be empty, and lists of objects.** An order with no lines fails on most applications, and the
   explorer leaves a list without an example out.
9. **Rules across fields from the bytecode:** a type choosing ids, fields that must differ or match, sums. These are
   most of the stops left on Fineract, and every business application has some.
10. **A 400 an application writes itself, with its exception caught.** The agent sees exceptions only at the
    framework's handlers, and keeps 500 characters of a message. An application with its own error handling, or
    Spring Boot's hidden binding errors, leaves the explorer only the response's words.
