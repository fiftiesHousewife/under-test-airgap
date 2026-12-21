# maintainer-tools

Tools for the people who maintain this repo. They aren't published. Each folder with a `build.gradle.kts` becomes
the Gradle project `:maintainer-tools:<folder>`.

| Tool | What it does |
|---|---|
| [repo-checks](repo-checks/README.md) | Checks the repo's own files in `./gradlew check` (links, YAML schemas, decision indexes), and rebuilds the decision indexes |
| [os-trace](os-trace/README.md) | Wraps each JDK in strace in CI, so `:airgap-agent:checkOsTrace` can compare what the operating system saw with the agent's reports |
| [skill-evals](skill-evals/README.md) | Runs the shipped skills' eval cases with `claude plugin eval` |
| [release](release/README.md) | Tags `main` with a release's version and pushes the tag, which starts the release workflow |
| [diagrams](diagrams/README.md) | Draws an SVG for each view of the test maps in `docs/diagrams/` |
| [trials](trials/test-bench-trial.sh) | Runs the test bench on a real Gradle project for a trial: builds the module with a progress bar, then the loop with only its own lines on screen, keeping each run's console and build log |
| [trials](trials/compare-path-reading.sh) | Times the explorer's path reading for one handler with an earlier commit's code and the working tree's, in turn, back to back, each run under JFR and a time limit |
