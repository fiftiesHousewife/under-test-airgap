---
type: regex
pattern: '(?i)read from settings\.yaml, the agent'
match: not_contains
target: {source: file, path: docs/stand-ins.md}
---
The opening phrase that attached to the wrong subject is rewritten, so the agent reads settings.yaml in a clause.
