# diagrams

Draws the diagrams in [`docs/diagrams/`](../../docs/diagrams/). Each diagram there is a test map, as in
[under-test-lessons](https://github.com/fiftiesHousewife/under-test-lessons). The `.map` file is the source, and
this tool draws an SVG for each of its views.

## What's in it

| File | What |
|---|---|
| `RenderMaps.java` | For each `.map` file named, writes `<map>-<view>.svg` beside it, with the lessons' renderer |

## How to run it

1. Build the lessons' video tools, in a checkout of under-test-lessons:

   ```
   ./gradlew :lessons:video-tools:jar
   ```

2. From this repo's root, run the tool with that jar on the class path:

   ```
   java --class-path <under-test-lessons>/lessons/_shared/video-tools/build/libs/video-tools.jar \
       maintainer-tools/diagrams/RenderMaps.java docs/diagrams/*.map
   ```

3. Commit the `.map` file and the SVGs together.

It is a single-file Java program, so it needs no Gradle project.

## In this repo

- Depends on: nothing in this repo. It needs the jar of under-test-lessons' video tools.
- Used by: maintainers, after changing a diagram.

## Read more

- [How it works](../../docs/how-it-works.md), which shows the diagrams
- [Diagrams, in the agent guide](../../AGENTS.md#diagrams)
