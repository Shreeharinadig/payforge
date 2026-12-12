package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class RefundApiTest extends PaymentTestSupport {

    @Test
    void partialRefundsAddUpAndAreShownOnThePayment() throws Exception {
        String payment = capturedPayment(1_000);

        refund(payment, 300, key()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amountMinor").value(300));
        refund(payment, 700, key()).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/payments/" + payment))
                .andExpect(jsonPath("$.data.refundedMinor").value(1_000));
        assertThat(count("ledger_transaction")).isEqualTo(3); // payment + 2 refunds
    }

    @Test
    void cannotRefundMoreThanWasPaid() throws Exception {
        String payment = capturedPayment(1_000);
        refund(payment, 600, key()).andExpect(status().isCreated());

        refund(payment, 401, key()).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("REFUND_EXCEEDS_PAYMENT"));
        assertThat(count("refund")).isEqualTo(1);
    }

    @Test
    void onlyCapturedPaymentsCanBeRefunded() throws Exception {
        String failed = idFrom(pay(createOrder(10_000_001), key()));
        refund(failed, 100, key()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE"));
        refund(UUID.randomUUID().toString(), 100, key()).andExpect(status().isNotFound());
    }

    @Test
    void refundNeedsKeyAndPositiveAmount() throws Exception {
        String payment = capturedPayment(1_000);
        refund(payment, 100, null).andExpect(status().isBadRequest());
        refund(payment, 0, key()).andExpect(status().isBadRequest());
        refund(payment, -5, key()).andExpect(status().isBadRequest());
    }

    @Test
    void sameKeyReplaysTheSameRefund() throws Exception {
        String payment = capturedPayment(1_000);
        String k = key();
        String first = idFrom(refund(payment, 400, k));

        refund(payment, 400, k).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(first));
        assertThat(count("refund")).isEqualTo(1);
    }

    @Test
    void sameKeyWithADifferentAmountIsRejected() throws Exception {
        String payment = capturedPayment(1_000);
        String k = key();
        refund(payment, 400, k).andExpect(status().isCreated());

        refund(payment, 500, k).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertThat(count("refund")).isEqualTo(1);
    }
}
