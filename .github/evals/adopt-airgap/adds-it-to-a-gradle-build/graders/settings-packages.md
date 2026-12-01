---
type: regex
pattern: 'packages:\s*\[?\s*["'']?com\.example\.orders\.'
match: contains
target: {source: file, path: testing/airgap.yaml}
---
The settings file names the packages too.
