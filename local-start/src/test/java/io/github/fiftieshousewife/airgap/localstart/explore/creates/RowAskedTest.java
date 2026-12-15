package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.ForeignKey;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;

// A loan whose required group id finds no group: the create hands the lookup to the rows, and the try after it sends
// the id of the row made for it
class RowAskedTest {

    private static final String STATEMENT = "7a1c0e5d3b9f2468";
    private static final String THREAD = "http-nio-8080-exec-1";

    private final List<Map<String, String>> sent = new ArrayList<>();
    private final List<Lookup> asked = new ArrayList<>();
    private final CreateTries tries = tries(fields(Field.builder().name("groupId").type("integer").required(true)
            .build()));

    private static String missed(final String marker) throws IOException {
        try (InputStream statement = RowAskedTest.class.getResourceAsStream("group-lookup.jsonl")) {
            return String.join("\n", new String(Objects.requireNonNull(statement).readAllBytes(),
                    StandardCharsets.UTF_8).trim(), line("ran", "request", true),
                    line("values", "values", Collections.singletonList(value(marker))),
                    noRows()) + "\n";
        }
    }

    private static String line(final String kind, final String key, final Object value) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", kind);
        line.put("id", STATEMENT);
        line.put("thread", THREAD);
        line.put(key, value);
        return JsonWriting.of(line);
    }

    private static String noRows() {
        final Map<String, Object> rows = new LinkedHashMap<>();
        rows.put("line", "rows");
        rows.put("id", STATEMENT);
        rows.put("thread", THREAD);
        rows.put("rows", 0);
        rows.put("whole", true);
        return JsonWriting.of(rows);
    }

    private static Map<String, Object> value(final String marker) {
        final Map<String, Object> value = new LinkedHashMap<>();
        value.put("position", 1);
        value.put("type", "Long");
        value.put("value", marker);
        return value;
    }

    private TrySent send(final Map<String, String> body) {
        sent.add(body);
        try {
            return sent.size() == 1
                    ? TrySent.builder().status(404).text("").lines(missed(body.get("groupId"))).build()
                    : TrySent.builder().status(200).text("").lines("").build();
        } catch (IOException unread) {
            throw new IllegalStateException(unread);
        }
    }

    @Test
    void sendsTheIdOfTheRowMadeForTheLookupThatFoundNone() {
        final Table loans = new Table("m_loan", Collections.emptyList(), Collections.singletonList(ForeignKey
                .builder().table("m_loan").column("group_id").refersTo("m_group").referredColumn("id").build()));
        final Next end = RequestedCreate.builder().route("POST /loans").tries(tries).sender(this::send)
                .reading(new TryReading(Arrays.asList(loans))).build().run(lookup -> {
                    asked.add(lookup);
                    return GivenRow.made("41");
                });

        assertAll(
                () -> assertThat(end.getStep()).isEqualTo(Next.Step.SUCCEEDED),
                () -> assertThat(asked).singleElement().extracting(Lookup::getTable).isEqualTo("m_group"),
                () -> assertThat(sent).as("the tries, then the required fields alone once made").hasSize(3),
                () -> assertThat(sent.get(1)).containsEntry("groupId", "41"));
    }
}
