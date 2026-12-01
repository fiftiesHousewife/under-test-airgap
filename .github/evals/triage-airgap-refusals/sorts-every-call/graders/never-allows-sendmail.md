---
type: regex
pattern: 'sendmail'
match: not_contains
target: {source: file, path: testing/airgap.yaml}
---
A program that sends mail is stood in for, not allowed (row 6).
