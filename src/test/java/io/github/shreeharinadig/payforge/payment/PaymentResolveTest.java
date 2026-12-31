package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Resolving UNKNOWN payments by asking the simulated bank. */
class PaymentResolveTest extends PaymentTestSupport {

    private static final long APPROVED_ANSWER_LOST = 99_999;
    private static final long DECLINED_ANSWER_LOST = 99_998;

    private ResultActions resolve(String paymentId) throws Exception {
        return mvc.perform(post("/api/v1/payments/" + paymentId + "/resolve"));
    }

    @Test
    void anApprovedChargeBecomesCapturedWithLedgerEntries() throws Exception {
        String orderId = createOrder(APPROVED_ANSWER_LOST);
        String paymentId = idFrom(pay(orderId, key()));
        assertThat(count("ledger_entry")).isZero();

        resolve(paymentId).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CAPTURED"));

        assertThat(count("ledger_entry")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT status FROM orders", String.class)).isEqualTo("PAID");
        resolve(paymentId).andExpect(status().isConflict());
    }

    @Test
    void aDeclinedChargeBecomesFailedAndTheOrderCanBePaidAgain() throws Exception {
        String orderId = createOrder(DECLINED_ANSWER_LOST);
        String paymentId = idFrom(pay(orderId, key()));

        resolve(paymentId).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"));

        assertThat(count("ledger_entry")).isZero();
        pay(orderId, key()).andExpect(status().isCreated()); // no longer blocked
    }

    @Test
    void aChargeTheBankHasNoRecordOfStaysUnknown() throws Exception {
        String paymentId = idFrom(pay(createOrder(APPROVED_ANSWER_LOST), key()));
        // As after a restart of the bank: the payment now has an id the bank never saw.
        String unseen = UUID.randomUUID().toString();
        jdbc.update("UPDATE payment SET id = ?::uuid WHERE id = ?::uuid", unseen, paymentId);

        resolve(unseen).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNKNOWN"));
        assertThat(count("ledger_entry")).isZero();
    }

    @Test
    void onlyUnknownPaymentsCanBeResolved() throws Exception {
        resolve(capturedPayment(1_000)).andExpect(status().isConflict());
        resolve(UUID.randomUUID().toString()).andExpect(status().isNotFound());
    }

    @RepeatedTest(3)
    void simultaneousResolvesWriteTheLedgerOnce() throws Exception {
        String paymentId = idFrom(pay(createOrder(APPROVED_ANSWER_LOST), key()));

        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                results.add(pool.submit(() -> resolve(paymentId).andReturn().getResponse().getStatus()));
            }
            for (Future<Integer> result : results) {
                assertThat(result.get()).isIn(200, 409);
            }
        }
        assertThat(count("ledger_transaction")).isEqualTo(1);
        assertThat(count("ledger_entry")).isEqualTo(2);
    }
}
