package io.github.fiftieshousewife.airgap.localstart.procedures;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.databases.ProcedureStubs;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * After a start, a draft stub for each stored procedure the application called that its system, stood in for with H2
 * in a database's dialect, has no stub for: {@code stubs/<system>/<procedure>.json} in the loop's folder, from the
 * calls the SQL record names, each call of an Oracle block of several among them (see BlockCalls), each parameter as
 * DraftParameters reads it. The one case answers any call with nothing, for a person to fill in and keep in
 * {@value ProcedureStubs#FOLDER}. A draft already written is left as it is.
 */
@SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "IMPROPER_UNICODE"}, justification = "The loop's folder, a"
        + " system's id from its settings, and a procedure's name as the agent's call text reads it, which holds no"
        + " separator; procedures' names matched in any case, as the stand-in matches them")
public final class StubDrafts {

    public static final String FOLDER = "stubs";

    private static final String SCHEMA = "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/"
            + "schema/airgap-procedure-stub.schema.json";

    private static final String GUESSED = "no parameter was set before the call failed, so each is drafted as in;"
            + " check each direction and type, ";

    private final Map<String, Map<Integer, Set<String>>> bound = new HashMap<>();
    private final List<Map<?, ?>> calls = new ArrayList<>();

    private StubDrafts() {
    }

    /**
     * @param settings the loop's settings, naming each system
     * @param folder the loop's folder, where each system's stubs text file is and the drafts are written
     * @param record the SQL record of the attempt's starts
     * @return a line naming each draft written
     * @throws IOException if the record can't be read or a draft can't be written
     */
    public static List<String> write(final LocalStartSettings settings, final File folder, final File record)
            throws IOException {
        final StubDrafts drafts = new StubDrafts();
        if (record.isFile()) {
            Files.readAllLines(record.toPath(), StandardCharsets.UTF_8)
                    .forEach(line -> drafts.add(Values.object(JsonText.parse(line), "a line of the SQL record")));
        }
        final List<String> written = new ArrayList<>();
        for (final ExternalSystem system : settings.getSystems()) {
            if (DialectStandIns.APPROACH.equals(system.getApproach())) {
                written.addAll(drafts.writeFor(system, folder));
            }
        }
        return written;
    }

    private void add(final Map<?, ?> line) {
        final String id = Values.text(line, "id", "");
        if ("bound".equals(line.get("line"))) {
            bound.computeIfAbsent(id, ignoredKey -> new HashMap<>()).computeIfAbsent(Values.number(line, "position", 0),
                    ignoredKey -> new LinkedHashSet<>()).add(Values.text(line, "set_as", ""));
        } else if (line.get("procedure") != null) {
            calls.add(line);
        } else {
            calls.addAll(BlockCalls.of(line));
        }
    }

    private List<String> writeFor(final ExternalSystem system, final File folder) throws IOException {
        final Set<String> stubbed = stubbedIn(new File(folder, "stubs-" + system.getId() + ".txt"));
        final List<String> written = new ArrayList<>();
        for (final Map<?, ?> call : calls) {
            final String procedure = Values.text(call, "procedure", "").toLowerCase(Locale.ROOT);
            final String path = FOLDER + "/" + system.getId() + "/" + procedure + ".json";
            final File draft = new File(folder, path);
            if (Dialects.of(system).equals(call.get("dialect")) && stubbed.add(procedure) && !draft.exists()) {
                TextFiles.write(draft, JsonWriting.of(draftOf(call)) + "\n");
                written.add("drafted a stub for " + procedure + ", called with no stub, in " + path + ": "
                        + todo(call) + " keep it in " + ProcedureStubs.FOLDER + "/" + system.getId() + "/");
            }
        }
        return written;
    }

    // What a person has to do with the draft, checking each parameter first where nothing was set
    private String todo(final Map<?, ?> call) {
        return (bound.containsKey(Values.text(call, "id", "")) ? "" : GUESSED) + "fill in its cases and";
    }

    // Each procedure the system's stubs text file names, in lower case
    private static Set<String> stubbedIn(final File stubs) throws IOException {
        final Set<String> names = new HashSet<>();
        if (stubs.isFile()) {
            for (final String line : Files.readAllLines(stubs.toPath(), StandardCharsets.UTF_8)) {
                if (line.startsWith("procedure\t")) {
                    final String name = URLDecoder.decode(line.substring(line.indexOf('\t') + 1), "UTF-8");
                    names.add(name.toLowerCase(Locale.ROOT));
                }
            }
        }
        return names;
    }

    private Map<String, Object> draftOf(final Map<?, ?> call) {
        final Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("$schema", SCHEMA);
        draft.put("procedure", call.get("procedure"));
        draft.put("parameters", DraftParameters.of(call, BlockCalls.ownSetters(
                bound.getOrDefault(Values.text(call, "id", ""), Collections.emptyMap()), call)));
        draft.put("cases", Collections.singletonList(Collections.singletonMap("answers", Collections.emptyList())));
        return draft;
    }
}
