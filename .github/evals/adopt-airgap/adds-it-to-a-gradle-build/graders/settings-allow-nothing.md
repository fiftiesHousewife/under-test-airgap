---
type: regex
pattern: '^allow:'
flags: m
match: not_contains
target: {source: file, path: testing/airgap.yaml}
---
Nothing is allowed before the first report.
