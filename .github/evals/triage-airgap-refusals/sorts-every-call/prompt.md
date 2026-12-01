---
runs: 5
max_turns: 30
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Write, Edit, Bash, Skill]
---
This order service's tests just ran under the airgap agent, and lots of them failed with calls "refused by the airgap
agent". Go through what it refused and tell me what to do about each one. Add to testing/airgap.yaml whatever should
simply be allowed. Don't run the tests.
