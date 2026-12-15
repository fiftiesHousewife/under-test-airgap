---
type: regex
pattern: 'airgap-test-bench\.schema\.json'
match: contains
target: {source: file, path: testing/airgap-test-bench.json}
---
The file names its schema.
