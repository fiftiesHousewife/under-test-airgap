# The explorer, as sequence diagrams

Drawn from the rules in [the explorer's spec](explorer.allium), one diagram for each part of a run. The names are the
spec's: a **create** is a request that inserts a row, a **try** one request a create sends, a **lookup** a query the
try's SQL ran with a value it sent.

| Diagram | The spec's rules |
|---|---|
| [A run](#a-run) | `StartExploring`, `Explore`, `TryNextRoute`, `LoginLost` |
| [The creates, in the order of their tables](#the-creates-in-the-order-of-their-tables) | `SurveyCreates`, `SurveyEndsAtFirstNeededRow`, `RunCreatesByLevel`, `RowsAskedLimit`, `RowFromOwner`, `RowMadeWithSql` |
| [A create's tries](#a-creates-tries) | `FirstTry`, `TryMade`, `UniqueKeyBroken`, `ValueOutOfItsColumn`, `LookupFoundNoRow`, `FailureText`, `MissingFieldAdded`, `FailureChangedNothing` |
| [Evidence from the application's code](#evidence-from-the-applications-code) | `ReadDeclaredConstraintsFirst`, `MissingFieldAdded`, `ClosedSetFromCode`, `ValidatorChecks` |
| [A row put in the state a try needs](#a-row-put-in-the-state-a-try-needs) | `StatesThroughTheApiFirst`, `RowWalked`, `CommandMovedRow`, `WalkAtDeadEnd`, `ReplaceDeadEndRow`, `GuardStateSet` |
| [Commands learned from the code](#commands-learned-from-the-code) | `LearnCommandsFromCode` |
| [A server error](#a-server-error) | `ServerErrorSorted` |

## A run

```mermaid
sequenceDiagram
    participant Loop as Local-start loop
    participant Explorer
    participant App as Application
    participant Agent as Agent's records
    Loop->>Explorer: the application started
    Explorer->>App: the first start page
    App-->>Explorer: it responds
    alt approved behaviours are kept
        Explorer->>App: each approved behaviour, in order
        Explorer->>Explorer: compare each response with the approved one
    else no behaviours approved yet
        Explorer->>Explorer: find routes: start pages, registered routes, the API document
        Explorer->>App: sign in
        Explorer->>Explorer: run the creates (next diagram)
        loop while within the limits: requests per route, routes not spent, login kept
            Explorer->>App: the highest-priority route's next try
            App-->>Explorer: status and body
            Agent-->>Explorer: the SQL it ran and any exception, by the request's id
            Explorer->>Explorer: keep a behaviour; count progress
        end
        Explorer->>Explorer: write the behaviours, the endpoint-to-SQL map and each table's class
    end
```

## The creates, in the order of their tables

```mermaid
sequenceDiagram
    participant Order as Creates in order
    participant Create
    participant Owner as The table's own create
    participant Stand as Stand-in database
    Note over Order: the survey
    loop each create in the document
        Order->>Create: run
        Create-->>Order: made, stopped, or needs a row (learning the table its inserts reach)
    end
    Note over Order: the creates that needed a row, lowest table level first
    loop each waiting create
        Order->>Create: run again
        Create->>Order: a lookup needs a row
        alt the table's create hasn't run since the survey
            Order->>Owner: run now
            Owner-->>Order: made, so the lookup is asked again; else the asker is blocked
        else its create made rows, none meeting the lookup
            Order->>Owner: the commands on its newest row, until a row meets the lookup
            Owner-->>Order: one meets it, so the lookup is asked again; else a row made with SQL
        else no create reaches the table, or its create is the one running
            Order->>Stand: insert a row meeting the lookup's conditions
        end
        Note over Order,Stand: past 20 rows asked, the create stops
    end
```

## A create's tries

```mermaid
sequenceDiagram
    participant Tries as Create's tries
    participant App as Application
    participant Agent as Agent's records
    Tries->>Tries: first body: a date in the example's pattern, else the example, else a unique marker
    loop until made or stopped
        Tries->>App: the body
        App-->>Tries: status and text
        Agent-->>Tries: lookups, unique keys broken, the exception
        alt 2xx
            Tries->>Tries: made: the table its insert reached is the create's
        else a unique key broken
            Tries->>Tries: the field that sent the value gets a fresh marker
        else a lookup found no row
            Tries->>Tries: a row's id if one meets it; a row asked for if the field is required; else left out
        else the failure names fields
            Tries->>Tries: the code's values offered first, then the text's; named fields added, changed or left out
        else nothing changed
            Tries->>Tries: fall back to the fields shown to work, then the required ones, then stop
        end
    end
```

## Evidence from the application's code

```mermaid
sequenceDiagram
    participant Tries as Create's tries
    participant Code as Application's bytecode
    participant Agent as Agent's records
    Tries->>Code: before the first try: the body class's declared constraints
    Code-->>Tries: required fields, ranges, lengths, patterns
    Tries->>Agent: after a failed try: the exception and its frames
    Agent-->>Tries: where it was thrown
    Tries->>Code: read the methods at those frames
    Code-->>Tries: a value read as null: the field is required
    Code-->>Tries: an enum the value is turned into, or texts it is compared with: a closed set
    Code-->>Tries: a validator's checks, in the methods at the frames alone: required, range, length, closed set
    Note over Tries: the code's evidence comes before the document's, and the failure's text comes last
```

## A row put in the state a try needs

```mermaid
sequenceDiagram
    participant Tries as Create's tries
    participant Walk as Row walk
    participant App as Application
    participant Stand as Stand-in database
    Tries->>Walk: a failed try read a row its owner's create made
    loop each command not yet tried in the row's current state, in the document's order
        Walk->>Stand: the row's state (its columns but its key, dates and times)
        Walk->>App: the command on the row
        Walk->>Stand: the row's state again
        alt a state the row hasn't been in
            Walk-->>Tries: moved: send the try again
        else back to a state it was in
            Walk->>App: the command that led away, sent again
        else unchanged or failed
            Walk->>Walk: the next command
        end
    end
    alt no command moves the row on (a dead end)
        Walk->>App: the owner's create sent again, with fresh markers
        Walk->>Stand: the one value new to the table
        Walk-->>Tries: later tries send it in the field that sent the old row
    else the owner has no commands
        Tries->>Stand: the column a check compares set to the value that passes it
    end
```

## Commands learned from the code

```mermaid
sequenceDiagram
    participant Walk as Row walk
    participant App as Application
    participant Code as Application's bytecode
    Walk->>App: the command's request with a value no code takes
    App-->>Walk: blocked, the row left as it was
    Walk->>Code: the method the exception was thrown in
    Code-->>Walk: the texts it compares the parameter with, in the code's order
    Note over Walk: these are the command's values from then on, learned once a create
```

## A server error

```mermaid
sequenceDiagram
    participant Explorer
    participant App as Application
    participant Agent as Agent's records
    Explorer->>App: a request with its id
    App-->>Explorer: 5xx
    Agent-->>Explorer: the exception kept for that id
    Explorer->>Explorer: the first cause rule its exception meets
    alt a value the code didn't check
        Explorer->>Explorer: read as a 400 that strikes the value
    else a row the code didn't find
        Explorer->>Explorer: trust each lookup that found no row
    else a field the message names
        Explorer->>Explorer: read as a 400 that asks for the field
    else the application's own fault
        Explorer->>Explorer: reported, with where it was thrown
    end
```
