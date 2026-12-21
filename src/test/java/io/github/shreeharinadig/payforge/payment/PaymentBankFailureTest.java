package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.shreeharinadig.payforge.bank.BankGateway;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** R7 when the bank call itself breaks (not just when the bank says "no answer"). */
class PaymentBankFailureTest extends PaymentTestSupport {

    @MockitoBean
    private BankGateway bank;

    @Test
    void aBrokenBankCallLeavesThePaymentUnknownAndWritesNoLedgerEntries() throws Exception {
        when(bank.charge(any())).thenThrow(new IllegalStateException("connection reset"));
        String orderId = createOrder(1_000);

        pay(orderId, key()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("UNKNOWN"));

        assertThat(count("ledger_entry")).isZero();
        pay(orderId, key()).andExpect(status().isConflict()); // an unknown payment still blocks
    }
}
