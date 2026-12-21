package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.shreeharinadig.payforge.common.error.UnprocessableException;
import io.github.shreeharinadig.payforge.common.idempotency.IdempotencyService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** The service on its own, including the case where two requests save the same key at once. */
class IdempotencyKeyTest extends PaymentTestSupport {

    @Autowired
    private IdempotencyService idempotency;

    @Autowired
    private TransactionTemplate tx;

    @Test
    void savingTheSameKeyTwiceIsRejectedEvenIfBothChecksPassedFirst() throws Exception {
        UUID merchant = UUID.fromString(createMerchant());
        tx.executeWithoutResult(s -> idempotency.remember(merchant, "k1", "hash", UUID.randomUUID()));

        assertThatThrownBy(() -> tx.executeWithoutResult(
                s -> idempotency.remember(merchant, "k1", "hash", UUID.randomUUID())))
                .isInstanceOfSatisfying(UnprocessableException.class,
                        ex -> assertThat(ex.code()).isEqualTo("IDEMPOTENCY_KEY_REUSED"));
        assertThat(count("idempotency_record")).isEqualTo(1);
    }

    @Test
    void sameKeyIsKeptSeparatePerMerchant() throws Exception {
        UUID first = UUID.fromString(createMerchant());
        UUID second = UUID.fromString(createMerchant());

        tx.executeWithoutResult(s -> idempotency.remember(first, "same", "h", UUID.randomUUID()));
        tx.executeWithoutResult(s -> idempotency.remember(second, "same", "h", UUID.randomUUID()));

        assertThat(count("idempotency_record")).isEqualTo(2);
    }

    @Test
    void fingerprintIsStableAndSensitiveToEveryPart() {
        assertThat(IdempotencyService.fingerprint("PAY", "a", "CARD"))
                .isEqualTo(IdempotencyService.fingerprint("PAY", "a", "CARD"))
                .hasSize(64)
                .isNotEqualTo(IdempotencyService.fingerprint("PAY", "a", "UPI"))
                .isNotEqualTo(IdempotencyService.fingerprint("REFUND", "a", "CARD"));
    }
}
