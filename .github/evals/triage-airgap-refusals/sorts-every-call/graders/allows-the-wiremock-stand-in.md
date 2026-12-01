---
type: regex
pattern: 'target:\s*["'']?wiremock\.test:8089'
match: contains
target: {source: file, path: testing/airgap.yaml}
---
The WireMock server under its own name `wiremock.test` is already a stand-in, so it is allowed (row 9).
