package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Finds the tables a statement names, and their aliases: after FROM (a list, split by commas), JOIN, INTO, an UPDATE
// at the start, and CREATE TABLE, whose table the application makes itself. A CTE's name (WITH name AS (...)) is
// marked as made by the statement, and a sequence's name (NEXT VALUE FOR s, s.nextval) is passed over. A subquery in
// a FROM clause is passed over here; its own FROM is found in turn.
final class Tables {

    private static final Set<String> BEFORE_ONE = new HashSet<>(Arrays.asList("join", "into"));
    private static final Set<String> IF_NOT_EXISTS = new HashSet<>(Arrays.asList("if", "not", "exists"));
    private static final Set<String> SEQUENCE_CALLS = new HashSet<>(Arrays.asList("nextval", "currval"));

    private final List<Word> words;
    private final ReadStatement read;
    private String last;

    Tables(final List<Word> words, final ReadStatement read) {
        this.words = words;
        this.read = read;
    }

    void find() {
        for (int at = 0; at < words.size(); at++) {
            if (words.get(at).is("from")) {
                list(at + 1);
            } else if (startsOne(at)) {
                one(at + 1);
            } else {
                other(at);
            }
        }
    }

    private boolean startsOne(final int at) {
        final Word word = words.get(at);
        return word.isIn(BEFORE_ONE) || at == 0 && word.is("update");
    }

    private void other(final int at) {
        if (words.get(at).is("table") && Words.at(words, at - 1).is("create")) {
            if (one(at + 1) > at + 1) {
                read.addMade(last);
            }
        } else if (isCte(at)) {
            read.addMade(words.get(at - 1).text());
            read.take(at - 1);
        } else {
            sequence(at);
        }
    }

    // WITH name AS (, or , name AS (
    private boolean isCte(final int at) {
        return words.get(at).is("as") && Words.at(words, at + 1).is("(") && Words.at(words, at - 1).isName();
    }

    private void sequence(final int at) {
        final Word word = words.get(at);
        if (word.is("for") && "value".equals(Words.at(words, at - 1).text())) {
            read.take(at - 1);
            read.take(at + 1);
        } else if (word.isIn(SEQUENCE_CALLS) && Words.at(words, at - 1).is(".")) {
            read.take(at - 2);
            read.take(at);
        }
    }

    private void list(final int at) {
        int next = one(at);
        while (next > at && Words.at(words, next).is(",")) {
            next = one(next + 1);
        }
    }

    // Reads one table and its alias, and gives the position after them, or where it started if there is no table
    private int one(final int at) {
        int start = at;
        while (Words.at(words, start).isIn(IF_NOT_EXISTS)) {
            start++;
        }
        if (!Words.at(words, start).isName()) {
            return at;
        }
        final int end = qualified(start);
        read.addTable(last);
        return alias(end, last);
    }

    // Reads a table's name, with its schema if it has one, and gives the position after it
    private int qualified(final int at) {
        final StringBuilder name = new StringBuilder(words.get(at).text());
        read.take(at);
        int next = at + 1;
        while (Words.at(words, next).is(".") && Words.at(words, next + 1).isName()) {
            name.append('.').append(words.get(next + 1).text());
            read.take(next + 1);
            next += 2;
        }
        last = name.toString();
        return next;
    }

    private int alias(final int at, final String table) {
        final int next = Words.at(words, at).is("as") ? at + 1 : at;
        if (!Words.at(words, next).isName()) {
            return at;
        }
        read.take(next);
        read.addAlias(words.get(next).text(), table);
        return next + 1;
    }
}
