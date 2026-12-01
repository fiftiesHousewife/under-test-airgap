---
type: regex
pattern: 'packages\.add\("com\.example\."\)'
match: not_contains
target: {source: file, path: build.gradle.kts}
---
The prefix is the shortest that covers the code, not wider.
