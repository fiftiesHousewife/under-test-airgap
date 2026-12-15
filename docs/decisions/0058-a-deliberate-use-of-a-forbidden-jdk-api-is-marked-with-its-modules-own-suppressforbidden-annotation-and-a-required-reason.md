---
status: accepted
decision-makers: Airgap maintainers
group: How this repo works
---

# A deliberate use of a forbidden JDK API is marked with its module's own SuppressForbidden annotation and a required reason

## Context and Problem Statement

The shared java-conventions plugin runs the forbidden-apis check on every source set. It fails the build on unsafe,
deprecated, internal or non-portable JDK APIs. A few uses in this repo are deliberate: the JDK's own HTTP server
behind local start's stand-in servers and two test servers, the agent's `setAccessible` reading a client the
application made, a probe's message on standard error, and a test program's output. The check needs a way to pass
each one, and a reviewer needs to see why each is there. How should a deliberate use be marked?

## Considered Options

* **An annotation with a required reason, one per module, in the package that uses it**  
  Each use carries `@SuppressForbidden("why")` at the method or class. The reason sits beside the code, and the
  compiler requires it. The annotation lives in the package that uses it, so no other package has to import it.
* **Exclude whole classes by name in the build**  
  The build file lists the classes. A class excluded for one use hides any later forbidden use in it, and the reason
  sits in the build file, away from the code.
* **A signatures file listing exceptions**  
  The exceptions are in one file, but they apply wherever the API is used, and the file sits away from the code it
  allows.

## Decision Outcome

Accepted, as the maintainers chose in conversation: a deliberate use of a forbidden JDK API is marked
`@SuppressForbidden` with a required reason.

* The annotation's `value()` is the reason, with no default, so the compiler requires it. It is kept in class files
  for the check to read.
* Each module has its own annotation, in the package that uses it: `agent`, `dialects`' `probes`, and local start's
  `servers`. A package that uses the annotation imports nothing from another package for it, so no package cycle
  follows.
* The root `build.gradle.kts` sets forbidden-apis' `suppressAnnotations` to `**.SuppressForbidden` for every project.
* AGENTS.md lists each deliberate use.

### Consequences

* Good: each exception sits beside the code it allows, with its reason, and covers only that method or class.
* Good: package dependencies stay one way.
* Bad: the annotation is copied into each module that needs it.
* Files: `airgap-agent/.../airgap-agent/SuppressForbidden.java`, `airgap-h2/rules/src/probes/.../probes/SuppressForbidden.java`,
  `airgap-test-bench/loop/.../servers/SuppressForbidden.java`, `build.gradle.kts`, and AGENTS.md's code standards.

## More Information

* Builds on: [The code-quality rules come from the shared java-conventions plugin, pinned to a version](0023-the-code-quality-rules-come-from-the-shared-java-conventions-plugin-pinned-to-a-version.md)
* Later decisions that build on this: none yet.
* Background: the [java-conventions](https://github.com/fiftiesHousewife/under-test-java-conventions) plugin's
  decisions.
