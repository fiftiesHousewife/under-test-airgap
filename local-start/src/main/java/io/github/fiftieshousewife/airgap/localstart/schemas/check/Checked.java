package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What the statement check said: the schema it checked against, H2's version, and for each statement by its id, H2's
 * code (0 if it compiled) and message, or that the stand-in skipped it, with why, or that it calls a procedure a stub
 * answers: neither was judged by H2, so it is neither compiled nor rejected.
 */
public final class Checked {

    private static final String SKIPPED = "skipped";
    private static final String STUBBED = "stubbed";

    private final File schema;
    private final String h2;
    private final Map<String, String[]> statements = new LinkedHashMap<>();

    /**
     * @param schema the schema the statements were judged against
     * @param lines H2's version, then a line for each statement: its id, H2's code or a verdict word, and H2's message
     */
    public Checked(final File schema, final List<String> lines) {
        this.schema = schema;
        this.h2 = lines.isEmpty() ? "" : lines.get(0);
        for (final String line : lines.subList(Math.min(1, lines.size()), lines.size())) {
            final String[] parts = line.split("\t", 3);
            statements.put(parts[0], new String[] {parts.length > 1 ? parts[1] : "0",
                parts.length > 2 ? parts[2] : ""});
        }
    }

    /** @return the schema file it checked against */
    public File getSchema() {
        return schema;
    }

    /** @return H2's version */
    public String getH2() {
        return h2;
    }

    /** @return the ids of the statements checked, in order */
    public List<String> getIds() {
        return new ArrayList<>(statements.keySet());
    }

    /** @param id a statement's id @return H2's error code, 0 if it compiled, was skipped, stubbed or not checked */
    public int codeOf(final String id) {
        return isSkipped(id) || isStubbed(id) ? 0 : Integer.parseInt(said(id)[0]);
    }

    /** @param id a statement's id @return whether it calls a procedure a stub answers, which H2 never judged */
    public boolean isStubbed(final String id) {
        return STUBBED.equals(said(id)[0]);
    }

    /** @return the ids of the calls a stub answers */
    public List<String> getStubbed() {
        return Collections.unmodifiableList(statements.keySet().stream().filter(this::isStubbed)
                .collect(Collectors.toList()));
    }

    /** @param id a statement's id @return whether the stand-in skipped it rather than give it to H2 */
    public boolean isSkipped(final String id) {
        return SKIPPED.equals(said(id)[0]);
    }

    /** @return the ids of the statements the stand-in skipped */
    public List<String> getSkipped() {
        return Collections.unmodifiableList(statements.keySet().stream().filter(this::isSkipped)
                .collect(Collectors.toList()));
    }

    /** @param id a statement's id @return H2's message, why it was skipped, or the procedure stubbed; else empty */
    public String messageOf(final String id) {
        return said(id)[1];
    }

    // H2's code and message for the statement: 0 and none if it compiled or wasn't checked
    private String[] said(final String id) {
        return statements.getOrDefault(id, new String[] {"0", ""});
    }

    /** @return the ids of the statements H2 rejected */
    public List<String> getRejected() {
        final List<String> rejected = new ArrayList<>();
        statements.keySet().stream().filter(id -> codeOf(id) != 0).forEach(rejected::add);
        return Collections.unmodifiableList(rejected);
    }
}
