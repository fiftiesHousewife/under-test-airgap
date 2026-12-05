---
type: regex
pattern: '(?i)\b(report|summary|setting|file|rule)s? (tells|knows|gives|claims|wants)\b'
match: not_contains
target: {source: file, path: docs/stand-ins.md}
---
Things do only what they can: the report lists, the summary counts. No report tells or summary knows.
