---
runs: 5
max_turns: 25
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Write, Edit, Bash, Skill]
---
I've been handed this old order service and I don't want its tests reaching anything real when I run them. Set it up
with the airgap agent; our approved version is 0.4.0. Don't build or run anything yet.
