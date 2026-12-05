---
type: regex
pattern: '5432'
match: contains
target: {source: file, path: docs/stand-ins.md}
---
The fact that the database on port 5432 is never reached survives.
