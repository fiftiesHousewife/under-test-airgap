---
type: regex
pattern: '"rates\.base-url"'
match: contains
target: {source: file, path: testing/airgap-local-start.json}
---
The rates service's setting is named.
