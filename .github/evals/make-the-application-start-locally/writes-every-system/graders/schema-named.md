---
type: regex
pattern: 'airgap-local-start\.schema\.json'
match: contains
target: {source: file, path: testing/airgap-local-start.json}
---
The file names its schema.
