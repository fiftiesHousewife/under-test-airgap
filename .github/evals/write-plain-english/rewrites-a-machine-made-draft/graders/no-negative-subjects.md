---
type: regex
pattern: '(?i)\b(nobody|no one|noone)\b'
match: not_contains
target: {source: file, path: docs/stand-ins.md}
---
No sentence has nobody or no one as its subject: the rewrite names who or what exists.
