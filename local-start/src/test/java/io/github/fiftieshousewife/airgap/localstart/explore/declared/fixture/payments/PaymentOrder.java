package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.payments;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.LocalTime;
import java.util.Currency;
import java.util.Locale;
import java.util.UUID;

// A body whose fields' Java types give their formats: a currency, a locale, a UUID, raw bytes, one character and a time
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
public class PaymentOrder {

    String payee;
    Currency currency;
    Locale language;
    UUID reference;
    byte[] signature;
    char priority;
    LocalTime cutOff;
}
