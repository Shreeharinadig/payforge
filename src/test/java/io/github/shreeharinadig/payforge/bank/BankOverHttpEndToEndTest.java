package io.github.shreeharinadig.payforge.bank;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Starts a real server in http mode, so the client talks to the simulated bank over the network. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = {"payforge.bank-client.mode=http", "server.port=8097"})
class BankOverHttpEndToEndTest {

    @Autowired
    private BankGateway bank;

    private BankResponse charge(long amountMinor) {
        return bank.charge(new BankChargeRequest(UUID.randomUUID(), amountMinor));
    }

    @Test
    void usesTheHttpClientAndGetsAllThreeOutcomes() {
        assertThat(bank).isInstanceOf(HttpBankGateway.class);
        assertThat(charge(5_000).status()).isEqualTo(BankResponse.Status.APPROVED);
        assertThat(charge(10_000_001).status()).isEqualTo(BankResponse.Status.DECLINED);
        assertThat(charge(99_999).status()).isEqualTo(BankResponse.Status.UNKNOWN);
    }
}
