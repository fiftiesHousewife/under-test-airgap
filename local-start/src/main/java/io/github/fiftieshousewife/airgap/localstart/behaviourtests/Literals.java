package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.CodeBlock;
import java.util.ArrayList;
import java.util.List;

// A string literal in generated code, cut into pieces joined with +, so that JavaPoet can wrap a long one, such as a
// value the explorer typed into a search box, within the line length this repo's checks allow
final class Literals {

    private static final int PIECE = 60;

    private Literals() {
    }

    static CodeBlock of(final String text) {
        final List<CodeBlock> pieces = new ArrayList<>();
        int from = 0;
        do {
            final int to = endOfPiece(text, from);
            pieces.add(CodeBlock.of("$S", text.substring(from, to)));
            from = to;
        } while (from < text.length());
        return CodeBlock.join(pieces, " +$W");
    }

    // After the last space, or a form's last &, within a piece's length; or at that length if the piece has neither
    private static int endOfPiece(final String text, final int from) {
        final int most = Math.min(text.length(), from + PIECE);
        final int space = Math.max(text.lastIndexOf(' ', most - 1), text.lastIndexOf('&', most - 1));
        return most < text.length() && space > from ? space + 1 : most;
    }
}
