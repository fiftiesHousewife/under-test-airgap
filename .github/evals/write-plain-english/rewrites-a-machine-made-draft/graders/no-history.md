---
type: regex
pattern: '(?i)(earlier versions|used to|until a trial|we changed|previously)'
match: not_contains
target: {source: file, path: docs/stand-ins.md}
---
The rewrite says what is true now; what earlier versions did, and the trial that changed it, are gone.
