package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import com.squareup.javapoet.CodeBlock;

// A string literal in generated code: whole if it is short, else cut after a form's &, a path's / or a space into
// pieces, each on a line of its own after a +, so the line stays within the length this repo's checks allow; each
// piece indented to the argument it continues
public final class Literals {

    private static final int PIECE = 70;

    private Literals() {
    }

    public static CodeBlock of(final String text) {
        final CodeBlock.Builder pieces = CodeBlock.builder().add("$>$>");
        int from = 0;
        do {
            final int to = endOfPiece(text, from);
            pieces.add(from == 0 ? "$S" : "\n+ $S", text.substring(from, to));
            from = to;
        } while (from < text.length());
        return pieces.add("$<$<").build();
    }

    // After the last &, / or space within a piece's length; or at that length if the piece has none
    private static int endOfPiece(final String text, final int from) {
        final int most = Math.min(text.length(), from + PIECE);
        final int join = Math.max(text.lastIndexOf(' ', most - 1),
                Math.max(text.lastIndexOf('&', most - 1), text.lastIndexOf('/', most - 1)));
        return most < text.length() && join > from ? join + 1 : most;
    }
}
