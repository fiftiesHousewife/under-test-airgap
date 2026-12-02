package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Finds the column a SELECT, UPDATE or DELETE compares alone with a placeholder in its WHERE clause (WHERE id = ?,
// WHERE o.id = ?): a candidate for its table's key, when more than one statement does so.
final class Keys {

    private static final Set<String> KEYED = new HashSet<>(Arrays.asList("select", "update", "delete"));
    private static final Set<String> AFTER_WHERE = new HashSet<>(Arrays.asList("order", "group", "limit", "offset",
            "fetch", "for", "returning", "union", ")"));

    private final List<Word> words;
    private final ReadStatement read;

    Keys(final List<Word> words, final ReadStatement read) {
        this.words = words;
        this.read = read;
    }

    void find() {
        final int where = Words.indexOf(words, "where", 0);
        if (KEYED.contains(read.getKind()) && where >= 0) {
            read.setSoleKey(sole(where, endOf(where + 1)));
        }
    }

    private int endOf(final int at) {
        int end = at;
        while (end < words.size() && !words.get(end).isIn(AFTER_WHERE)) {
            end++;
        }
        return end;
    }

    // The column, where the WHERE clause is only <column> = ? or <table>.<column> = ?
    private Reference sole(final int where, final int end) {
        final int length = end - where - 1;
        final boolean compared = Words.at(words, end - 1).isPlaceholder() && Words.at(words, end - 2).is("=");
        return compared && (length == 3 || length == 5) ? read.referenceAt(end - 3) : null;
    }
}
