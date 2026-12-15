---
type: regex
pattern: '"rates\.base-url"'
match: contains
target: {source: file, path: testing/airgap-test-bench.json}
---
The rates service's setting is named.
