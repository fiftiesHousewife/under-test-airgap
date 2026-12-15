package io.github.fiftieshousewife.airgap.agentapi.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import org.junit.jupiter.api.Test;

// Credentials are replaced wherever a report or a log could hold them: a URL's user name and password, a query
// parameter, property, JSON field or command-line argument named as a secret, and an Authorization header's token.
// Text with no credential in it is left as it is.
class SecretsTest {

    @Test
    void replacesEachFormOfCredential() {
        assertAll(
                () -> assertThat(Secrets.removedFrom("ldap://admin:hunter2@ldap.example.invalid:389/dc=example"))
                        .isEqualTo("ldap://ldap.example.invalid:389/dc=example"),
                () -> assertThat(Secrets.removedFrom("https://api.example.invalid/orders?id=7&access_token=abc&p=2"))
                        .isEqualTo("https://api.example.invalid/orders?id=7&access_token=***&p=2"),
                () -> assertThat(Secrets.removedFrom("tool --password hunter2 -Ddb.password=tiger --api-key=K9 go"))
                        .isEqualTo("tool --password *** -Ddb.password=*** --api-key=*** go"),
                () -> assertThat(Secrets.removedFrom("{\"user\":\"ann\",\"password\":\"hunter2\",\"n\":1}"))
                        .isEqualTo("{\"user\":\"ann\",\"password\":\"***\",\"n\":1}"),
                () -> assertThat(Secrets.removedFrom("user=ann&client_secret=s3cr3t&grant_type=password"))
                        .isEqualTo("user=ann&client_secret=***&grant_type=password"),
                () -> assertThat(Secrets.removedFrom("Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.x.y"))
                        .isEqualTo("Authorization: ***"),
                () -> assertThat(Secrets.removedFrom("sent Basic YW5uOmh1bnRlcjI= on")).isEqualTo("sent Basic *** on"));
    }

    @Test
    void replacesASecretKnownByItsShape() {
        assertAll(
                () -> assertThat(Secrets.removedFrom("x=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.c2lnbmF0dXJl&y=1"))
                        .isEqualTo("x=***&y=1"),
                () -> assertThat(Secrets.removedFrom("id AKIAIOSFODNN7EXAMPLE used")).isEqualTo("id *** used"),
                () -> assertThat(Secrets.removedFrom("git clone ghp_" + "a1B2c3D4e5F6g7H8i9J0a1B2c3D4e5F6g7H8 now"))
                        .isEqualTo("git clone *** now"),
                () -> assertThat(Secrets.removedFrom("slack xoxb-1234567890-abcdefghij here"))
                        .isEqualTo("slack *** here"),
                () -> assertThat(Secrets.removedFrom("-----BEGIN RSA PRIVATE KEY-----\nMIIEow\n"
                        + "-----END RSA PRIVATE KEY----- after")).isEqualTo("***-----END RSA PRIVATE KEY----- after"));
    }

    @Test
    void leavesTextWithNoCredentialAsItIs() {
        assertAll(
                () -> assertThat(Secrets.removedFrom("db.example.invalid:5432")).isEqualTo("db.example.invalid:5432"),
                () -> assertThat(Secrets.removedFrom("/usr/bin/git status --short"))
                        .isEqualTo("/usr/bin/git status --short"),
                () -> assertThat(Secrets.removedFrom("jdbc:h2:mem:orders;MODE=PostgreSQL"))
                        .isEqualTo("jdbc:h2:mem:orders;MODE=PostgreSQL"),
                () -> assertThat(Secrets.removedFrom(null)).isNull());
    }

    @Test
    void readsALongBodyOfLettersInGoodTime() {
        final StringBuilder letters = new StringBuilder();
        while (letters.length() < 65_536) {
            letters.append("abcdefghijklmnopqrstuvwxyz");
        }
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> Secrets.removedFrom(letters.toString()));
    }
}
