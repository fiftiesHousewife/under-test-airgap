package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The key pair that stands in for a login server's signing keys, for an application that checks the tokens sent to
 * it against the server's key set (a JWKS, at a setting such as Spring's
 * {@code spring.security.oauth2.resourceserver.jwt.jwk-set-uri}). A stand-in server serves the public key as a key
 * set, and the explorer sends tokens signed with the private key. The private key is kept in the loop's folder, under
 * the build's own folder, so each start of one loop serves the same key; it signs only tokens for this machine.
 */
public final class SigningKeys {

    public static final String APPROACH = "signing-keys";
    static final String FILE = "signing-key.der";

    private static final String RSA = "RSA";
    private static final String KEY_ID = "airgap";
    private static final int BITS = 2048;
    private static final Duration LIFE = Duration.ofDays(1);
    private static final Base64.Encoder URL = Base64.getUrlEncoder().withoutPadding();
    private static final Pattern WEB_ADDRESS = Pattern.compile("https?://.*");

    private final RSAPrivateCrtKey key;

    private SigningKeys(final RSAPrivateCrtKey key) {
        this.key = key;
    }

    /**
     * @param folder the loop's folder, which keeps the private key; null to keep it in memory only
     * @return the keys kept there, made now if it has none
     * @throws IOException if the key can't be read or written
     */
    public static SigningKeys in(final File folder) throws IOException {
        final File file = folder == null ? null : new File(folder, FILE);
        try {
            return isKept(file) ? read(file) : made(file);
        } catch (GeneralSecurityException unreadable) {
            throw new IOException("airgap: the signing key in " + folder + " can't be read", unreadable);
        }
    }

    private static boolean isKept(final File file) {
        return file != null && file.isFile();
    }

    private static SigningKeys read(final File file) throws IOException, GeneralSecurityException {
        return new SigningKeys((RSAPrivateCrtKey) KeyFactory.getInstance(RSA)
                .generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(file.toPath()))));
    }

    // New keys, kept in the file unless it is null
    private static SigningKeys made(final File file) throws IOException, GeneralSecurityException {
        final KeyPairGenerator generator = KeyPairGenerator.getInstance(RSA);
        generator.initialize(BITS);
        final SigningKeys made = new SigningKeys((RSAPrivateCrtKey) generator.generateKeyPair().getPrivate());
        if (file != null) {
            Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
            Files.write(file.toPath(), made.key.getEncoded());
        }
        return made;
    }

    // What a signing-keys system's server serves: the key set, at the path of its first HTTP address, which its setting
    // gets after the server's address, or at / for none; null for a system with another approach
    static RecordedResponses servedFor(final ExternalSystem system, final File folder) throws IOException {
        if (!APPROACH.equals(system.getApproach())) {
            return null;
        }
        final String path = system.getAddresses().stream().filter(address -> WEB_ADDRESS.matcher(address).matches())
                .map(address -> URI.create(address).getRawPath()).filter(part -> part != null && !part.isEmpty())
                .findFirst().orElse("/");
        return RecordedResponses.only(path, in(folder).keySet());
    }

    // The public key, as a JSON Web Key Set
    String keySet() {
        final Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", RSA);
        jwk.put("kid", KEY_ID);
        jwk.put("use", "sig");
        jwk.put("alg", "RS256");
        jwk.put("n", unsigned(key.getModulus()));
        jwk.put("e", unsigned(key.getPublicExponent()));
        return JsonWriting.of(Collections.singletonMap("keys", Collections.singletonList(jwk)));
    }

    /**
     * @param claims the token's claims, such as its subject and the roles or scopes the application checks
     * @param clock the time the token is issued at; it lasts a day
     * @return a JSON Web Token holding the claims, signed with RS256
     * @throws IOException if the JDK can't sign with RSA
     */
    public String token(final Map<String, ?> claims, final Clock clock) throws IOException {
        final Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "RS256");
        header.put("typ", "JWT");
        header.put("kid", KEY_ID);
        final Map<String, Object> body = new LinkedHashMap<>(claims);
        final long now = clock.instant().getEpochSecond();
        body.putIfAbsent("iat", now);
        body.putIfAbsent("exp", now + LIFE.getSeconds());
        final String signed = encoded(JsonWriting.of(header)) + "." + encoded(JsonWriting.of(body));
        try {
            final Signature rs256 = Signature.getInstance("SHA256withRSA");
            rs256.initSign(key);
            rs256.update(signed.getBytes(StandardCharsets.US_ASCII));
            return signed + "." + URL.encodeToString(rs256.sign());
        } catch (GeneralSecurityException unsigned) {
            throw new IOException("airgap: the JDK can't sign a token with RSA", unsigned);
        }
    }

    private static String encoded(final String json) {
        return URL.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    // A JSON Web Key's number: its bytes, big-endian, without the sign byte BigInteger adds
    private static String unsigned(final BigInteger number) {
        final byte[] bytes = number.toByteArray();
        return URL.encodeToString(bytes[0] == 0 ? Arrays.copyOfRange(bytes, 1, bytes.length) : bytes);
    }
}
