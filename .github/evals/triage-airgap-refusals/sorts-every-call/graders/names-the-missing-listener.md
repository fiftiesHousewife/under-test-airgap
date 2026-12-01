---
type: regex
pattern: 'listener|airgap-junit'
flags: i
match: contains
target: last_message
---
A call with no test means the JUnit listener is missing, and the reply says so.
