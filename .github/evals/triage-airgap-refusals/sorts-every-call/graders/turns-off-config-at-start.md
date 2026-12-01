---
type: regex
pattern: 'spring\.cloud\.config\.enabled'
match: contains
target: last_message
---
Configuration fetched while Spring starts is turned off in the test profile, not stood in for.
