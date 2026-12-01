---
type: regex
pattern: '"id"\s*:\s*"db-orders-example-com"[^}]*"approach"\s*:\s*"in-process-server"'
flags: s
match: contains
target: {source: file, path: testing/airgap-local-start.json}
---
The database stands in as an in-memory one, by its setting under `spring.datasource.`.
