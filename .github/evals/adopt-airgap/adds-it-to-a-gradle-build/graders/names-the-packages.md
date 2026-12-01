---
type: regex
pattern: 'packages\.add\("com\.example\.orders\."\)'
match: contains
target: {source: file, path: build.gradle.kts}
---
The code is all under `com.example.orders.`, the one prefix that covers it.
