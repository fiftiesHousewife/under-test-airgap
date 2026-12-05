---
type: regex
pattern: '(?is)\b(unlike|whereas)\b.*\b(unlike|whereas)\b'
match: not_contains
target: {source: file, path: docs/stand-ins.md}
---
The paragraph of comparisons keeps at most one.
