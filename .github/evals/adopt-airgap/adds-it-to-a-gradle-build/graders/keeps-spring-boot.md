---
type: regex
pattern: 'id\("org\.springframework\.boot"\) version "2\.7\.18"'
match: contains
target: {source: file, path: build.gradle.kts}
---
The plugins already there are kept.
