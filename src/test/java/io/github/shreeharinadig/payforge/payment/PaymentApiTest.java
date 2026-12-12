package io.github.shreeharinadig.payforge.payment;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class PaymentApiTest extends PaymentTestSupport {

    @Test
    void successfulPaymentIsCapturedMarksOrderPaidAndWritesOneBalancedLedgerTransaction()
            throws Exception {
        String orderId = createOrder(5_000);

        pay(orderId, key())
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.data.status").value("CAPTURED"))
                .andExpect(jsonPath("$.data.amountMinor").value(5_000))
                .andExpect(jsonPath("$.data.refundedMinor").value(0));

        mvc.perform(get("/api/v1/orders/" + orderId))
                .andExpect(jsonPath("$.data.status").value("PAID"));
        assertThat(count("ledger_transaction")).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT sum(CASE direction WHEN 'DEBIT' THEN amount_minor ELSE -amount_minor END)
                FROM ledger_entry""", Long.class)).isZero();
    }

    @Test
    void declinedPaymentFailsLeavesOrderOpenAndAllowsRetry() throws Exception {
        String orderId = createOrder(10_000_001);

        pay(orderId, key()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("FAILED"));
        mvc.perform(get("/api/v1/orders/" + orderId))
                .andExpect(jsonPath("$.data.status").value("CREATED"));
        assertThat(count("ledger_transaction")).isZero();

        // A failed payment does not block another attempt (a new key means a new attempt).
        pay(orderId, key()).andExpect(status().isCreated());
        assertThat(count("payment")).isEqualTo(2);
    }

    @Test
    void unknownBankResultStaysUnknownAndBlocksASecondPayment() throws Exception {
        String orderId = createOrder(99_999);

        pay(orderId, key()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("UNKNOWN"));
        assertThat(count("ledger_entry")).isZero();

        pay(orderId, key()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE"));
        assertThat(count("payment")).isEqualTo(1);
    }

    @Test
    void paidOrderCannotBePaidAgain() throws Exception {
        String orderId = createOrder(1_000);
        pay(orderId, key()).andExpect(status().isCreated());

        pay(orderId, key()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE"));
        assertThat(count("payment")).isEqualTo(1);
    }

    @Test
    void idempotencyKeyIsRequired() throws Exception {
        String orderId = createOrder(1_000);
        pay(orderId, null).andExpect(status().isBadRequest());
        pay(orderId, " ").andExpect(status().isBadRequest());
        pay(orderId, "x".repeat(65)).andExpect(status().isBadRequest());
        assertThat(count("payment")).isZero();
    }

    @Test
    void unknownOrderIs404() throws Exception {
        pay(UUID.randomUUID().toString(), key()).andExpect(status().isNotFound());
    }

    @Test
    void sameKeyReplaysTheSamePaymentWithoutCharging() throws Exception {
        String orderId = createOrder(2_000);
        String k = key();
        String first = idFrom(pay(orderId, k));

        pay(orderId, k).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(first));

        assertThat(count("payment")).isEqualTo(1);
        assertThat(count("ledger_transaction")).isEqualTo(1);
    }

    @Test
    void sameKeyForADifferentOrderIsRejected() throws Exception {
        String k = key();
        String merchant = createMerchant(); // keys are scoped per merchant
        pay(createOrder(merchant, 2_000), k).andExpect(status().isCreated());

        pay(createOrder(merchant, 2_000), k).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertThat(count("payment")).isEqualTo(1);
    }

    @Test
    void databaseItselfRejectsTwoLivePaymentsForOneOrder() throws Exception {
        String orderId = createOrder(3_000);
        pay(orderId, key()).andExpect(status().isCreated());

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO payment (id, order_id, amount_minor, currency, method, status,
                                     created_at, version)
                VALUES (?, ?, 3000, 'INR', 'CARD', 'PROCESSING', now(), 0)""",
                UUID.randomUUID(), UUID.fromString(orderId)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void readsOnePaymentAndReturns404ForMissing() throws Exception {
        String id = capturedPayment(700);
        mvc.perform(get("/api/v1/payments/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id));
        mvc.perform(get("/api/v1/payments/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void listsWithFiltersAndPaging() throws Exception {
        String merchant = createMerchant();
        String orderA = createOrder(merchant, 100);
        pay(orderA, key());
        pay(createOrder(merchant, 10_000_001), key()); // FAILED
        pay(createOrder(merchant, 200), key());

        mvc.perform(get("/api/v1/payments")).andExpect(jsonPath("$.data.items", hasSize(3)));
        mvc.perform(get("/api/v1/payments?status=FAILED"))
                .andExpect(jsonPath("$.data.items", hasSize(1)));
        mvc.perform(get("/api/v1/payments?orderId=" + orderA))
                .andExpect(jsonPath("$.data.items", hasSize(1)));
        mvc.perform(get("/api/v1/payments?size=2"))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.totalItems").value(3));
    }
}
