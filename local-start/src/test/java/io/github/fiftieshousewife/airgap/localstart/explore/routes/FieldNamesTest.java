package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A field's name, word by word, suggests a value a form takes (a telephone's in telephone or mobilePhone, not in
// hotelName; a date's in birthDate, not in update), the names an answer may give its value under (id for one whose
// last word is id, not for paid), and the field it confirms: another's with a word such as confirm added, or a 2 for
// a secret or an email address, not for an address's second line; two fields confirming one name are left alone.
class FieldNamesTest {

    @Test
    void suggestsAValueByWholeWordsOfTheName() {
        assertAll(
                () -> assertThat(FieldNames.hinted("mobilePhone")).containsExactly("0123456789"),
                () -> assertThat(FieldNames.hinted("birth_date")).containsExactly("2000-01-01"),
                () -> assertThat(FieldNames.hinted("hotelName")).isEmpty(),
                () -> assertThat(FieldNames.hinted("dateFormat")).containsExactly("yyyy-MM-dd"),
                () -> assertThat(FieldNames.hinted("format")).isEmpty(),
                () -> assertThat(FieldNames.hinted("lastUpdate")).isEmpty(),
                () -> assertThat(FieldNames.hinted("postTitle")).isEmpty(),
                () -> assertThat(FieldNames.isEdge("airgap")).isTrue(),
                () -> assertThat(FieldNames.isEdge("A-17")).isFalse());
    }

    @Test
    void namesWhereAnAnswerMayGiveAFieldsValue() {
        assertAll(
                () -> assertThat(FieldNames.alike("staff.orderId")).containsExactly("staff.orderid", "orderid", "id"),
                () -> assertThat(FieldNames.alike("paid")).containsExactly("paid", "paid"));
    }

    @Test
    void copiesTheValueOfTheFieldAFieldConfirms() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("secret", "s3cret");
        values.put("secretConfirm", "x");
        values.put("confirm_email", "y");
        values.put("email", "a@example.invalid");
        values.put("mail", "b@example.invalid");
        values.put("mail2", "q");
        values.put("pin2", "z");
        values.put("pin", "1234");
        FieldNames.copyConfirmed(values, "pin2");
        assertThat(values).containsEntry("secretConfirm", "s3cret").containsEntry("confirm_email", "a@example.invalid")
                .containsEntry("mail2", "b@example.invalid").containsEntry("pin2", "z");
    }

    @Test
    void leavesAFieldThatConfirmsNoneOrOneOfTwo() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("address", "1 Main Street");
        values.put("address2", "Flat 2");
        values.put("repeatInterval", "5");
        values.put("userCode", "u");
        values.put("user.code", "v");
        values.put("userCodeAgain", "w");
        FieldNames.copyConfirmed(values, null);
        assertThat(values).containsEntry("address2", "Flat 2").containsEntry("repeatInterval", "5")
                .containsEntry("userCodeAgain", "w");
    }

    @Test
    void makesEachNameAndExternalIdOfACreateUniqueButNoneTheSettingsGive() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("name", "Head Office");
        values.put("externalId", "ext");
        values.put("username", "mifos");
        values.put("currencyCode", "USD");
        FieldNames.madeUnique(values, Collections.singletonMap("username", "mifos"), 11);
        assertThat(values).containsEntry("name", "Head Officeb").containsEntry("externalId", "extb")
                .containsEntry("username", "mifos").containsEntry("currencyCode", "USD");
    }

    @Test
    void fillsANumberOrABooleanOnlyWithValuesOfItsType() {
        assertAll(
                () -> assertThat(FieldNames.fillersFor("integer")).containsExactly("1"),
                () -> assertThat(FieldNames.fillersFor("boolean")).containsExactly("true", "false"),
                () -> assertThat(FieldNames.fillersFor("string")).contains("airgap"));
    }
}
