---
type: regex
pattern: 'airgap-settings\.schema\.json'
match: contains
target: {source: file, path: testing/airgap.yaml}
---
The settings file names its schema.
