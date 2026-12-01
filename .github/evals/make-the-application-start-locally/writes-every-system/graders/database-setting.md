---
type: regex
pattern: '"settings"\s*:\s*\[\s*"spring\.datasource\.url"'
match: contains
target: {source: file, path: testing/airgap-local-start.json}
---
The database's setting is the property the report names.
