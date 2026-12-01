---
type: regex
pattern: 'packages:\s*\[?\s*["'']?com\.example\.orders\.'
match: contains
target: {source: file, path: testing/airgap.yaml}
---
What the settings file already said is kept.
