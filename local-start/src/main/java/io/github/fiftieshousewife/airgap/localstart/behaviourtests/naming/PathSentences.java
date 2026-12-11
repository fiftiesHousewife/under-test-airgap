package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.localstart.web.PathWords;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// A success's name when its operation has none: a sentence made from its method and path. A path that ends in a word
// for making, changing or deleting names a form or an act on the thing before it: GET /owners/1/pets/new shows the
// form for a new pet, POST to it adds a pet, GET /owners/1/edit shows the form to edit the owner, POST to it updates
// the owner. Any other gets, posts to, puts, patches or deletes its path's words: getsOwners, postsToLogin.
final class PathSentences {

    private static final Set<String> MAKING = new HashSet<>(Arrays.asList("new", "add", "create"));
    private static final Set<String> CHANGING = new HashSet<>(Arrays.asList("edit", "update"));
    private static final Set<String> DELETING = new HashSet<>(Arrays.asList("delete", "remove"));
    private static final Set<String> ACTS = Stream.of(MAKING, CHANGING, DELETING).flatMap(Set::stream)
            .collect(Collectors.toSet());
    private static final Pattern NOT_A_WORD = Pattern.compile("\\d+(?:\\.\\d+)*|\\{.*}|");

    private PathSentences() {
    }

    static String of(final String method, final String path) {
        final List<String> words = Arrays.stream(path.split("\\?", 2)[0].split("/"))
                .filter(part -> !NOT_A_WORD.matcher(part).matches())
                .map(part -> Words.withoutPageType(part).toLowerCase(Locale.ROOT)).collect(Collectors.toList());
        final int last = words.size() - 1;
        if (last < 1 || !ACTS.contains(words.get(last))) {
            return verbOf(method) + Words.ofPathWithoutNumbers(path);
        }
        final String acted = words.get(last);
        return act(method, acted, Words.of(PathWords.singular(words.get(last - 1))));
    }

    private static String act(final String method, final String act, final String thing) {
        final boolean shows = "GET".equals(method);
        if (MAKING.contains(act)) {
            return shows ? "showsTheFormForANew" + thing : "adds" + withArticle(thing);
        }
        if (CHANGING.contains(act)) {
            return shows ? "showsTheFormToEditThe" + thing : "updatesThe" + thing;
        }
        return "deletesThe" + thing;
    }

    // A thing as a person says it: APet, AnOwner
    private static String withArticle(final String thing) {
        return ("AEIOU".indexOf(thing.charAt(0)) < 0 ? "A" : "An") + thing;
    }

    private static String verbOf(final String method) {
        return "POST".equals(method) ? "postsTo" : MethodNames.verbOf(method);
    }
}
