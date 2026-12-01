---
type: regex
pattern: 'production_profiles:\s*\[?\s*["'']?prd'
match: contains
target: {source: file, path: testing/airgap.yaml}
---
The `prd` profile, which names a production database, is a production profile.
