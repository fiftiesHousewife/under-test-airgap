---
type: regex
pattern: "/api/v2/rates/GBP"
match: contains
target: {source: file, path: src/characterization-tests/resources/airgap/rates-example-com/answers.json}
---
The response already kept stays: the built one is added, not written over it.
