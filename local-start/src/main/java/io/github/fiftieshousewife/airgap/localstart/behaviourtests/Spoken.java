package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.words.NameWords;

// A test class's name as words, for its display name
final class Spoken {

    private Spoken() {
    }

    // RetrieveAnAccountingClosure gives "retrieve an accounting closure"
    static String words(final String name) {
        return NameWords.spoken(name);
    }
}
