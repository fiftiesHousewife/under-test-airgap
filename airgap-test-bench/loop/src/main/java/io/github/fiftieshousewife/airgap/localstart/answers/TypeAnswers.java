package io.github.fiftieshousewife.airgap.localstart.answers;

// Builds an answer for a type, as one JSON library reads it: Jackson's or Gson's.
interface TypeAnswers {

    // Returns {content type, body}, or nothing if no answer that reads back could be built
    String[] answer(TypeNames type);
}
