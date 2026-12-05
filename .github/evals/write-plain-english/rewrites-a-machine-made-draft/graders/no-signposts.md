---
type: regex
pattern: "(?i)(it's worth noting|in summary|let me know)"
match: not_contains
target: {source: file, path: docs/stand-ins.md}
---
The signposts, the restating summary and the chat leftover are cut.
