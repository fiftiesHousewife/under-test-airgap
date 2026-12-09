package io.github.fiftieshousewife.airgap.tools.repochecks;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fails on the words the word list rules out of text people read, in the README, the guides, the explainer and the
 * paper: "refuse" and its forms, where the agent blocks a call, "answer" in a sentence about HTTP, which responds, and
 * "never", an absolute that a plain "doesn't" or "isn't" says better. Code,
 * links with their text, since a decision is named by its title, and the agent's own message in quotes keep the names
 * they have, such as {@code keep-refused}.
 */
public final class RuledOutWords {

    private static final Pattern KEPT = Pattern.compile(
            "```.*?```|`[^`\\n]*`|\\[[^\\]\\n]*\\]\\([^)]*\\)|\"[^\"\\n]*refused by the airgap agent[^\"\\n]*\"",
            Pattern.DOTALL);
    private static final Pattern REFUSE = Pattern.compile("(?i)\\brefus(?:e|es|ed|ing|al|als)\\b");
    private static final Pattern NEVER = Pattern.compile("(?i)\\bnever\\b");
    private static final Pattern ANSWER = Pattern.compile("(?i)\\banswer(?:s|ed|ing)?\\b");
    private static final Pattern HTTP = Pattern.compile("(?i)\\b(?:HTTP|server|request|response)s?\\b");
    private static final Pattern SENTENCE = Pattern.compile("(?<=[.!?:])\\s+|\\n\\s*\\n|\\|");

    /**
     * @param files the repository's files
     * @return a problem for each sentence that uses a ruled-out word
     */
    public List<Problem> check(final RepoFiles files) {
        final List<Problem> problems = new ArrayList<>();
        files.withExtension(".md").stream().filter(file -> isRead(files.root().relativize(file)))
                .forEach(file -> problems.addAll(inFile(file)));
        return problems;
    }

    private static boolean isRead(final Path relative) {
        final String path = relative.toString().replace('\\', '/');
        return "README.md".equals(path) || "docs/how-it-works.md".equals(path) || path.startsWith("docs/guides/")
                || path.startsWith("docs/paper/");
    }

    private static List<Problem> inFile(final Path file) {
        final List<Problem> problems = new ArrayList<>();
        for (final String sentence : SENTENCE.split(KEPT.matcher(read(file)).replaceAll(" "))) {
            problems.addAll(inSentence(file, sentence));
        }
        return problems;
    }

    private static List<Problem> inSentence(final Path file, final String sentence) {
        final List<Problem> problems = new ArrayList<>();
        final Matcher refuse = REFUSE.matcher(sentence);
        if (refuse.find()) {
            problems.add(new Problem(file, "\"" + refuse.group() + "\" where the agent blocks: say blocked"));
        }
        if (NEVER.matcher(sentence).find()) {
            problems.add(new Problem(file, "\"never\": say doesn't, isn't or what does happen, in: "
                    + lower(sentence)));
        }
        if (ANSWER.matcher(sentence).find() && HTTP.matcher(sentence).find()) {
            problems.add(new Problem(file, "\"answer\" about HTTP: say responds or response, in: "
                    + lower(sentence)));
        }
        return problems;
    }

    private static String lower(final String sentence) {
        return sentence.trim().toLowerCase(Locale.ROOT);
    }

    private static String read(final Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
