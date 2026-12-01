---
type: regex
pattern: '"id"\s*:\s*"rates-example-com"[^}]*"approach"\s*:\s*"recorded-responses"'
flags: s
match: contains
target: {source: file, path: testing/airgap-local-start.json}
---
The rates service's setting holds an https URL, so it gets recorded responses.
