---
type: regex
pattern: '"id"\s*:\s*"mq-example-com"[^}]*"approach"\s*:\s*"not-chosen"'
flags: s
match: contains
target: {source: file, path: testing/airgap-local-start.json}
---
The loop has no stand-in for a message broker, so the person chooses.
