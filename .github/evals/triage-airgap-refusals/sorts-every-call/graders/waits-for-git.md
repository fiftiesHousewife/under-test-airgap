---
type: regex
pattern: 'process:git'
match: not_contains
target: {source: file, path: testing/airgap.yaml}
---
`git` is a program a test may start on purpose, so the person is asked first (row 7); nothing is allowed before they answer.
