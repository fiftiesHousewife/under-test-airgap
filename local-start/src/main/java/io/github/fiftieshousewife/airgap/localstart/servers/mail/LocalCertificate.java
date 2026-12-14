package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

// A key and a self-signed certificate for this machine, localhost and 127.0.0.1, made for one run of the loop and held
// only in memory, so the mail stand-in can take TLS as a company's mail server does. The application trusts it through
// a setting beside its mail server's host (see SettingNames#trustBeside); nothing else does
@SuppressFBWarnings(value = "DMI_RANDOM_USED_ONLY_ONCE", justification = "One SecureRandom makes the key, the"
        + " password and the serial, and seeds the context")
final class LocalCertificate {

    private static final String SIGNED_WITH = "SHA256withRSA";
    private static final String SHA256_WITH_RSA = "1.2.840.113549.1.1.11";
    private static final String COMMON_NAME = "2.5.4.3";
    private static final String ALTERNATIVE_NAMES = "2.5.29.17";
    private static final int DNS_NAME = 0x82;
    private static final int IP_ADDRESS = 0x87;
    private static final int VERSION = 0xA0;
    private static final int EXTENSIONS = 0xA3;
    private static final int KEY_BITS = 2048;
    private static final int SERIAL_BITS = 64;
    private static final Duration VALID = Duration.ofDays(30);
    private static final String HOST = "localhost";

    private LocalCertificate() {
    }

    static SSLContext context(final Clock clock) throws IOException {
        try {
            final SecureRandom random = new SecureRandom();
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(KEY_BITS, random);
            final KeyPair keys = generator.generateKeyPair();
            final char[] password = Long.toString(random.nextLong() >>> 1, Character.MAX_RADIX).toCharArray();
            final KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
            store.load(null, password);
            store.setKeyEntry(HOST, keys.getPrivate(), password,
                    new Certificate[] {certificate(keys, clock.instant(), random)});
            final KeyManagerFactory managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            managers.init(store, password);
            final SSLContext context = SSLContext.getInstance("TLS");
            context.init(managers.getKeyManagers(), null, random);
            return context;
        } catch (GeneralSecurityException unmade) {
            throw new IOException("airgap: the mail stand-in's certificate couldn't be made", unmade);
        }
    }

    private static Certificate certificate(final KeyPair keys, final Instant now, final SecureRandom random)
            throws GeneralSecurityException {
        final byte[] signedWith = Der.tagged(Der.SEQUENCE, Der.objectId(SHA256_WITH_RSA), Der.nothing());
        final byte[] name = Der.tagged(Der.SEQUENCE, Der.tagged(Der.SET, Der.tagged(Der.SEQUENCE,
                Der.objectId(COMMON_NAME), Der.text(HOST))));
        final byte[] body = Der.tagged(Der.SEQUENCE, Der.tagged(VERSION, Der.number(BigInteger.valueOf(2))),
                Der.number(new BigInteger(SERIAL_BITS, random)), signedWith, name,
                Der.tagged(Der.SEQUENCE, Der.time(now.minus(Duration.ofDays(1))), Der.time(now.plus(VALID))), name,
                keys.getPublic().getEncoded(), Der.tagged(EXTENSIONS, Der.tagged(Der.SEQUENCE, alternativeNames())));
        final Signature signer = Signature.getInstance(SIGNED_WITH);
        signer.initSign(keys.getPrivate());
        signer.update(body);
        return CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(
                Der.tagged(Der.SEQUENCE, body, signedWith, Der.bits(signer.sign()))));
    }

    // The names it is for: localhost and the loopback address, as a client checks the host it connected to
    private static byte[] alternativeNames() {
        return Der.tagged(Der.SEQUENCE, Der.objectId(ALTERNATIVE_NAMES), Der.octets(Der.tagged(Der.SEQUENCE,
                Der.tagged(DNS_NAME, HOST.getBytes(StandardCharsets.US_ASCII)),
                Der.tagged(IP_ADDRESS, new byte[] {127, 0, 0, 1}))));
    }
}
