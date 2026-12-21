package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.persistence.Column;
import jakarta.persistence.Table;

public class Assembled {

    private final Assembler assembler = new Assembler();
    private final NoteRepository notes;

    public Assembled(final NoteRepository notes) {
        this.notes = notes;
    }

    public Object create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Note note = assembler.assemble(body);
        note.touch();
        return notes.saveAndFlush(note);
    }

    public interface NoteRepository extends LendRows.Repository<Note, Long> {
    }

    public static class Assembler {

        Note assemble(final JsonObject body) {
            final String title = body.get("title").getAsString();
            final Note note = body.has("pinned") ? Note.pinned(title, body.get("text").getAsString())
                    : Note.plain(title, body.get("text").getAsString());
            note.touch();
            return note;
        }
    }

    @Table(name = "m_note")
    public static final class Note {

        @Column(name = "title", nullable = false, length = 50)
        private final String title;
        @Column(name = "note")
        private final String text;
        private int touched;

        Note(final String title, final String text) {
            this.title = title.trim();
            this.text = text;
        }

        static Note pinned(final String title, final String text) {
            return new Note(title, text);
        }

        static Note plain(final String title, final String text) {
            return new Note(title, text);
        }

        void touch() {
            touched++;
        }
    }
}
