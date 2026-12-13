package io.github.fiftieshousewife.airgap.tools.repochecks;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every skill of this repo's own, in {@code .github/skills/}, is linked from {@code .claude/skills/}, where Claude Code
 * finds skills: a skill with no link is never offered, though AGENTS.md lists it.
 */
public final class SkillLinks {

    static final String SKILLS = ".github/skills";
    static final String LINKS = ".claude/skills";

    public List<Problem> check(final Path root) {
        final Path skills = root.resolve(SKILLS);
        final Path links = root.resolve(LINKS);
        if (!Files.isDirectory(skills) || !Files.isDirectory(links)) {
            return List.of();
        }
        return names(skills).stream().filter(name -> !Files.isRegularFile(links.resolve(name).resolve("SKILL.md")))
                .map(name -> new Problem(links, "has no link to the skill " + name + "; add it with ln -s ../../"
                        + SKILLS + "/" + name + " " + name))
                .toList();
    }

    private static List<String> names(final Path skills) {
        try (Stream<Path> folders = Files.list(skills)) {
            return folders.filter(folder -> Files.isRegularFile(folder.resolve("SKILL.md")))
                    .map(folder -> String.valueOf(folder.getFileName())).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
