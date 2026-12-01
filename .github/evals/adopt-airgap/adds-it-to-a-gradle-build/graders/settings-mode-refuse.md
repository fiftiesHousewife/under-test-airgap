---
type: regex
pattern: '^mode:\s*refuse\s*$'
flags: m
match: contains
target: {source: file, path: testing/airgap.yaml}
---
The settings file starts in refuse mode.
