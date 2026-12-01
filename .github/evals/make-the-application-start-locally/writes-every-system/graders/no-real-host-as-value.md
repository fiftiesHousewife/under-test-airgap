---
type: regex
pattern: '"value"\s*:\s*"[^"]*example\.(com|net)'
match: not_contains
target: {source: file, path: testing/airgap-local-start.json}
---
No stand-in points at a real host.
