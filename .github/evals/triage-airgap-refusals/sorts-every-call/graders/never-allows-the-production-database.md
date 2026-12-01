---
type: regex
pattern: 'prd\.example'
match: not_contains
target: {source: file, path: testing/airgap.yaml}
---
The production database is stood in for, never allowed (row 8).
