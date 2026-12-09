---
name: write-plain-english
description: Write and edit English that reads like a careful person wrote it, not a model. Use whenever you write or edit docs, guides, code comments, Javadoc, commit messages, backlog notes or replies to a person in this repo.
---

# Writing plain English

Readers spot machine-made prose in a sentence or two, and then they stop trusting it. This skill lists the habits
that give it away and how to fix each. [GLOSSARY.md](../../../GLOSSARY.md) still decides which words to use.

## Before you write
- Say who reads it and what they need to do next. Write that first.
- Pick the form before the words: a table, a list, a code block or a sentence.
- Use the glossary's word for each idea, every time. A new synonym looks like a new thing.
- Use the technology's own word where it has one: request and response for HTTP, query, result set and row for
  a database, connection and host lookup for the network. An everyday word in its place (an answer, a reply) reads
  as a metaphor.

## Checklist for every draft
- [ ] Each sentence has one idea and about 20 words or fewer.
- [ ] The subject is a real thing that does something: a person, local start, the agent, a file.
- [ ] Every subject and object is something that exists. Rewrite a "no X", "nobody", "no one" or "nothing",
  as subject or object: "the error names no system" becomes "the error message doesn't mention a system".
- [ ] Each comparison is one the reader needs. One "X, not Y" in a paragraph at most.
- [ ] Each modifier sits next to what it describes, and each sentence ends on a word that carries meaning.
- [ ] Each "it", "this", "that" and "they" points at one thing the reader can name without looking back. Where a
  sentence holds two things it could mean, name the thing again: "alters that behaviour", not "alters it".
- [ ] A thing does only what it can: a file holds, a list lists, a message mentions, a test shows. "Names" is
  a metaphor for a thing: use holds, lists, mentions or shows. It doesn't give, claim, tell,
  know or want. The glossary's defined terms, such as refuse, stay.
- [ ] Each colon or semicolon could be a full stop. If it could, make it one.
- [ ] Asides use a full stop, a comma or brackets, never an em dash.
- [ ] Lists of three are there because there are three things.
- [ ] A sentence that counts its points ("for two reasons", "three things matter") is followed by a numbered
  list of them, one item each, not by paragraphs starting "The first is".
- [ ] "Change" says what changed: a code change, a data change, a change to the settings.
- [ ] The last sentence adds something. Cut it if it restates the paragraph.
- [ ] Words from the list below are gone.
- [ ] Each glossary term is a link to its entry, `GLOSSARY.md#<term>`, the first time a document uses it, where it is
  used in the glossary's sense.
- [ ] A term or phrasal verb a newcomer might not know, such as "stand in for", is explained where it first appears,
  or replaced by plain words: "replace with a stand-in".
- [ ] It says what is true now. No history: not what something used to be, what was tried, which test run or trial
  found it, what is on the backlog, or what is left to do. That goes in commit messages, the backlog's `notes:`
  and decision records. Link to a decision record for why, by its name.
- [ ] Read it aloud. Anything you wouldn't say to a colleague, rewrite.

## Patterns

| Pattern | Why it sounds machine-made | Rewrite | Before -> after |
|---|---|---|---|
| **Negative subject** | The reader builds a set, then empties it. People rarely talk this way | Make the subject the thing that exists, and put the "not" in the verb, or use an adjective | "a system no setting names" -> "a system the settings don't list", or "an unlisted system" |
| | | | "the first time anyone runs an old service, nobody knows what it will reach" -> "the first time a team runs an old service, it doesn't know what the service will reach" |
| | | | "an application nobody wrote for us" -> "an application written by others" |
| | | | "a statement nobody recorded" -> "an unrecorded statement" |
| **Not X but Y** ("not just", "rather than", "it's not X, it's Y") | Models use it to sound insightful. It makes the reader hold the wrong idea first | State Y. Mention X only if the reader would expect it | "The baseline isn't a list of exceptions, it's a record of known calls" -> "The baseline records the calls a project is known to make" |
| **Too many comparisons** ("X versus Y", "X, unlike Y", "X, whereas Y", "instead of" sentence after sentence) | Models explain by contrast out of habit. Each comparison makes the reader hold two things | Say what the thing is or does. Compare only where the reader would mix the two up | "Unlike the baseline, which lists known calls, the allowlist decides which calls go ahead" -> "The allowlist decides which calls go ahead." |
| **Dangling modifier** (an opening phrase whose subject isn't the sentence's subject) | The reader attaches the phrase to the wrong thing | Make the phrase's doer the subject, or turn the phrase into a clause | "Read from the record, the inferrer finds each table" -> "The inferrer reads the record and finds each table" |
| **Stranded preposition** (a sentence or clause ending on "of", "to", "from", "with") | Fine in speech, but in a long sentence the reader loses track of its object | Leave it in a short sentence. In a long one, move the preposition before its object, or name the object again | "the file whose path the setting gives a launch the address of" -> "the file at the path the setting gives" |
| **Chain of colons and semicolons** | One sentence carries a paragraph. The colon announces a reveal | Split into sentences, or a numbered list if it's steps | "read the settings ...; stand in for each chosen system; start the application ...: then it is finished" -> 1. Read the settings. 2. Start a stand-in for each system. 3. Launch the application. 4. Stop when a launch builds nothing new. |
| **Heavy front, verb at the end** | The reader waits for the verb through a long subject | Put the actor and verb first | "By default a launch that reaches a system the settings don't list stops, for you to add it." -> "By default local start stops at an unlisted system, so you can add it." |
| **Em dash aside** | The strongest single sign of model text | Full stop, comma or brackets. Often the aside can go | "The agent — a jar on the command line — refuses calls" -> "The agent is a jar on the command line. It refuses risky calls." |
| **Rule of three** | Three items sound complete, so models make up the third | Keep the real items. Two is fine | "accepting what is clean, stable and new" -> "accepting what is new and passes twice" |
| **Avoiding "is"** ("serves as", "acts as", "functions as", "represents", "boasts", "offers") | Inflated where a plain verb works | Use "is", "has" or the real verb | "The baseline serves as a record of known calls" -> "The baseline lists known calls" |
| **Hidden verb** (a noun made from a verb, "-tion", "-ment") | Formal and slow; hides who acts | Use the verb | "performs the redirection of connections" -> "redirects connections" |
| **Passive hiding the actor** | The reader can't tell who does it | Name the actor | "The schema is inferred" -> "Local start infers the schema" |
| **Trailing "-ing" clause** (", ensuring ...", ", highlighting ...") | Bolts on a shallow analysis | Cut it, or make it a sentence with a subject | "It refuses the call, ensuring nothing reaches production" -> "It refuses the call. The call never reaches production." |
| **Significance and salience** ("This matters.", "crucially", "the key point is", "it's worth noting") | Tells the reader to care instead of showing why | Cut the flag. Say the fact | "It's worth noting that a launch stops at the first refusal" -> "A launch stops at the first refusal." |
| **Signposts and verdicts** ("Here's the thing", "The honest answer is", "The trap is", "In short", "In summary") | Announces a sentence instead of writing it | Delete the signpost | "The trap is that H2 accepts it" -> "H2 accepts it, and Oracle doesn't." |
| **Things that act like people** (a setting "gives", rules "claim", a report "tells", a file "knows" or "wants") | Each verb is a small metaphor, and the reader has to translate it back | Use the literal verb: holds, names, sets, lists, shows, needs. Or name the person or program that acts | "the address the setting gives" -> "the address the setting holds"; "the claims of agreement" -> "the tests that show agreement" |
| **Stock metaphor** ("load-bearing", "earns its keep", "under the hood", "first-class", "heavy lifting") | Model favourites; vague | Say the literal thing | "this check earns its keep" -> "this check found two bugs" |
| **Hedge stack** ("may potentially", "generally tends to", "in most cases typically") | Sounds unsure and padded | One hedge, only where it's true | "may potentially fail" -> "may fail" |
| **Restating summary** | Closes on what the reader just read | End at the last new fact | Cut "In short, local start keeps launching until it's ready." after a paragraph that said so |
| **Elegant variation** | A new name per sentence reads as new things | One word per idea, from the glossary | "stand-in ... double ... fake ... substitute" -> "stand-in" each time |
| **Unclear pronoun** ("it", "this", "that", "they" after a sentence that names two or more things) | The reader has to guess which thing it means, and may guess wrong | Name the thing again, with "that" or "the" | "tests record what the component does, and fail when a change alters it" -> "... fail when a change alters that behaviour" |
| **Noun stack** | Four nouns in a row; the reader has to parse it | Use "of", "for" or a verb | "stand-in server answer file schema" -> "the schema for a stand-in server's answers" |
| **Chat leftovers** ("Certainly!", "Great question", "I hope this helps", "Let me know if") | Customer-service tone | Answer, then stop | "Certainly! Here's the fix. Let me know if you need more." -> "Fixed in `Choosing.java`." |
| **Claimed care** ("carefully reviewed", "while preserving", "ensured that") | Unverifiable; common in model commit messages | Say what changed and how you checked it | "Carefully refactored while preserving behaviour" -> "Split `chooseFor` in two; local start's tests pass unchanged." |

## Words to replace

| Instead of | Write |
|---|---|
| delve into, dive into | look at, read |
| leverage, utilise | use |
| ensure | make sure, or say what is checked |
| robust, comprehensive, seamless | say what it handles: "works on JDK 8 to 25" |
| facilitate, enable | let, help |
| crucial, pivotal, key, vital | important, or cut |
| underscore, highlight, showcase | show |
| additionally, furthermore, moreover | also, or start a new sentence |
| in order to | to |
| a number of, various | some, or the number |
| at this time, currently | now, or cut |
| simply, just, easily, quickly (in steps) | cut |
| please note | cut |
| reach, reached (a system, a database, a host) | connect to, connected to |
| never | doesn't, isn't, or say what does happen. The repo check fails on it in the docs people read |
| whatever (settings, it reached) | the, or name the thing |

## By kind of text

### Guides and the README
- Lead with what the reader does. A guide is a task: steps, then reference.
- Prefer a table over a paragraph of cases, a numbered list over a sentence of steps, and a code block over a
  description of a command.
- Short sentences, everyday words, "you" for the reader.
- One idea per paragraph, three sentences at most.

### A README
A reader decides in under a minute whether the project is for them. The order follows
[Art of README](https://github.com/hackergrrl/art-of-readme) and [Standard Readme](https://github.com/RichardLitt/standard-readme);
the README is the front door to the [Diátaxis](https://diataxis.fr) kinds of docs, and links to them.

1. The name, the badges, and one line saying what it does.
2. What it does, for whom: a table or a few bullets, with a picture if one shows it better.
3. The quick start: the fewest steps to a first result, as code blocks, for each build tool.
4. What the reader gets: an example of the output, short.
5. A table of the guides, one task each, and of the other docs.
6. Limits, in a few lines, linking to the full list.
7. Licence.

- Keep it under about 200 lines. Troubleshooting, every option and how it is tested go in guides and the design.
- No version numbers, history or plans: say what it does now. The backlog holds what is coming.
- Every feature a user can reach has a line and a link. Check the README when a feature lands.

### Code comments and Javadoc
- Name things so the code needs no comment. Rename before you write a comment.
- A comment says why, when the code can't. It never says what the code did before, what was tried, or which trial
  found it. That goes in the commit message or the backlog item's `notes:`.
- One or two lines. A paragraph comment means the class or method needs a better name or splitting.
- Full sentences, not fragments with "else null".

Before (`LocalStart.java`, above `stopFor`):

```java
// A port on this machine local start didn't open, or a call refused again; else null
```

After:

```java
// Why local start must stop: a call to a port it didn't open, or a call still refused
// after its stand-in was written. Null when it can go on
```

### Commit messages
- Keep this repo's form: the subject states what is now true, in the present tense ("Local start infers a
  database's schema"), in about 70 characters or fewer.
- One change per subject. A subject with a colon and a list is two commits or a body.
- The body says why, and how you checked it: the test, the trial, the JDK.

Before: "The plan for steps 3 and 4 in detail: choosing by rules kept as data, HTTP, kept refused by what the start
shows; accepting what is clean, stable and new"

After: "The plan says how local start chooses stand-ins and accepts what it built", with the details in the body.

### Replies to a person
- Answer first, in one sentence. Then the evidence.
- Say what you did and what you didn't, plainly. Leave out praise, apology and offers of more help.

## Don't overcorrect
- A dash, a colon or a "not" is fine when it is the clearest way. Fix the habit, one sentence at a time.
- Aim for clear. Keep a qualifier the reader needs, even if it makes the sentence longer.
- Swapping em dashes for semicolons or colons keeps the habit. Use full stops.
