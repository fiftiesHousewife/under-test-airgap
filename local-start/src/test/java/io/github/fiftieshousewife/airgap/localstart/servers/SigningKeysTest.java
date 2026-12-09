package io.github.fiftieshousewife.airgap.localstart.servers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The loop's signing keys: a token the explorer sends verifies against the key set the stand-in server serves, the key
// is kept in the loop's folder, and the key set is served at the path of the system's address
class SigningKeysTest {

    private static final Clock NOON = Clock.fixed(Instant.parse("2026-01-02T12:00:00Z"), ZoneOffset.UTC);
    private static final Base64.Decoder URL = Base64.getUrlDecoder();

    @Test
    void signsATokenTheKeySetVerifies(@TempDir final Path folder) throws IOException {
        final SigningKeys keys = SigningKeys.in(folder.toFile());
        final String token = keys.token(Collections.singletonMap("authorities",
                Collections.singletonList("ROLE_ANY")), NOON);
        final String[] parts = token.split("\\.");
        final Map<?, ?> claims = (Map<?, ?>) JsonText.parse(decoded(parts[1]));
        assertAll(
                () -> assertThat(verifies(keys.keySet(), token)).isTrue(),
                () -> assertThat(decoded(parts[0])).isEqualTo("{\"alg\":\"RS256\",\"typ\":\"JWT\",\"kid\":\"airgap\"}"),
                () -> assertThat(claims.get("authorities")).isEqualTo(Collections.singletonList("ROLE_ANY")),
                () -> assertThat(((Number) claims.get("exp")).longValue() - ((Number) claims.get("iat")).longValue())
                        .isEqualTo(86_400L));
    }

    @Test
    void keepsTheKeyInTheFolderForEachStartOfOneLoop(@TempDir final Path folder) throws IOException {
        final String first = SigningKeys.in(folder.toFile()).keySet();
        assertAll(
                () -> assertThat(new File(folder.toFile(), SigningKeys.FILE)).isFile(),
                () -> assertThat(SigningKeys.in(folder.toFile()).keySet()).isEqualTo(first),
                () -> assertThat(SigningKeys.in(null).keySet()).isNotEqualTo(first));
    }

    @Test
    void servesTheKeySetAtThePathOfTheSystemsAddress(@TempDir final Path folder) throws IOException {
        final ExternalSystem keys = ExternalSystem.builder().id("login").approach(SigningKeys.APPROACH)
                .addresses(Collections.singletonList("http://login.example.invalid:9090/auth/.well-known/jwks.json"))
                .build();
        final ExternalSystem bare = keys.toBuilder().addresses(Collections.singletonList("login.example.invalid:9090"))
                .build();
        assertAll(
                () -> assertThat(SigningKeys.servedFor(keys, folder.toFile())
                        .answer("GET", "/auth/.well-known/jwks.json").getBody())
                        .startsWith("{\"keys\":[{\"kty\":\"RSA\""),
                () -> assertThat(SigningKeys.servedFor(bare, folder.toFile()).answer("GET", "/")).isNotNull(),
                () -> assertThat(SigningKeys.servedFor(keys.toBuilder().approach("recorded-responses").build(),
                        folder.toFile())).isNull());
    }

    private static boolean verifies(final String keySet, final String token) throws GeneralSecurityException {
        final int signature = token.lastIndexOf('.');
        final Map<?, ?> key = (Map<?, ?>) ((List<?>) ((Map<?, ?>) JsonText.parse(keySet)).get("keys")).get(0);
        final PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(
                number(key.get("n")), number(key.get("e"))));
        final Signature rs256 = Signature.getInstance("SHA256withRSA");
        rs256.initVerify(publicKey);
        rs256.update(token.substring(0, signature).getBytes(StandardCharsets.US_ASCII));
        return rs256.verify(URL.decode(token.substring(signature + 1)));
    }

    private static BigInteger number(final Object encoded) {
        return new BigInteger(1, URL.decode((String) encoded));
    }

    private static String decoded(final String part) {
        return new String(URL.decode(part), StandardCharsets.UTF_8);
    }
}
