---
type: regex
pattern: "/api/v2/rates/EUR"
match: contains
target: {source: file, path: src/characterization-tests/resources/airgap/rates-example-com/answers.json}
---
The built answer is kept in the adopted fixture, answers.json.
