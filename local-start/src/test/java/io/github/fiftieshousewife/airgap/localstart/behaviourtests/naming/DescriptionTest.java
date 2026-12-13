package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ABehaviour.delete;
import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ABehaviour.firstSent;
import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ABehaviour.get;
import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ABehaviour.post;
import static io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ABehaviour.put;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Each test is described by what it does, what it sent that tells it apart, and what it wrote or how it went
class DescriptionTest {

    private static final String CLOSURES = "/api/glclosures";
    private static final String LABELS = "/labels/{id}";
    private static final String UPDATE_LABEL = "update label set label = ? where id = ?";

    private static String described(final ABehaviour behaviour, final Map<String, String> first, final String path) {
        return Description.displayed(behaviour.asMap(), Optional.of(first), path);
    }

    private static ABehaviour creatingAClosure(final int status) {
        return post(CLOSURES).operation("Create an Accounting Closure").status(status);
    }

    @Test
    void describesWhatEachTestDoesWhatTellsItApartAndHowItWent() {
        final Map<String, String> first = firstSent("comments", "Closed", "closingDate", "2024-01-31");
        assertAll(
                () -> assertThat(described(creatingAClosure(200).sent("comments", "Closed"), first, CLOSURES))
                        .isEqualTo("creating an accounting closure succeeds"),
                () -> assertThat(described(creatingAClosure(201).sent("comments", "Bills")
                        .sent("closingDate", "2000-01-01"), first, CLOSURES))
                        .isEqualTo("creating an accounting closure with comments \"Bills\" and closing date"
                                + " 2000-01-01 succeeds"),
                () -> assertThat(described(creatingAClosure(200).sent("comments", ""), first, CLOSURES))
                        .isEqualTo("creating an accounting closure with an empty comments succeeds"),
                () -> assertThat(described(creatingAClosure(302), first, CLOSURES))
                        .isEqualTo("creating an accounting closure redirects"));
    }

    @Test
    void namesTheMethodInCamelCaseWithoutTheValuesOrThePathsOwnField() {
        final String oneClosure = "/api/glclosures/{glClosureId}";
        assertThat(Description.named(get(oneClosure).status(200).sent("glClosureId", "7").asMap(),
                Optional.of(firstSent("glClosureId", "4")), oneClosure))
                .isEqualTo("gettingApiGlclosuresByGlClosureIdSucceeds");
    }

    // A success described by the rows it wrote and the tables it wrote them to, never by a marker the explorer made up
    @Test
    void describesASuccessByTheRowsItWroteAndTheTablesItWroteThemTo() {
        final Map<String, String> first = firstSent("label", "Rent");
        assertAll(
                () -> assertThat(described(put(LABELS).status(200).sent("label", "agzr5q").ran(UPDATE_LABEL),
                        first, LABELS)).isEqualTo("putting labels by id updates a row in the label table"),
                () -> assertThat(described(put(LABELS).status(200).ran("select id from label where id = ?"),
                        first, LABELS)).isEqualTo("putting labels by id writes no row"),
                () -> assertThat(described(put(LABELS).status(200).ran("select id from label where id = ?")
                        .wrote("db/audit_entry", "inserted"), first, LABELS))
                        .isEqualTo("putting labels by id adds a row to the audit entry table"),
                () -> assertThat(described(delete(LABELS).status(204).ran(
                        "delete from rel_operation__label where label_id = ?", "delete from public.label where id = ?"),
                        first, LABELS))
                        .isEqualTo("deleting labels by id deletes a row from the rel operation label and label tables"),
                () -> assertThat(described(put(LABELS).status(302).sent("label", "agzr5q"), first, LABELS))
                        .isEqualTo("putting labels by id redirects"));
    }

    // The row's id, which the path names and the body may send again, tells a reader nothing "by id" doesn't
    @Test
    void leavesOutAFieldThePathNamesOrAValueThePathHolds() {
        final ABehaviour renaming = put("/api/labels/{labelId}").status(200).sent("labelId", "1105")
                .sent("id", "1105").sent("name", "Bills").ran(UPDATE_LABEL);
        assertThat(described(renaming, firstSent("name", "Rent"), LABELS))
                .isEqualTo("putting labels by id with name \"Bills\" updates a row in the label table");
    }
}
