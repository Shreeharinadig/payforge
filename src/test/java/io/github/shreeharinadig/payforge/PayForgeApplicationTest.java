package io.github.shreeharinadig.payforge;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.shreeharinadig.payforge.bank.BankGateway;
import io.github.shreeharinadig.payforge.bank.BankSimulatorProperties;
import io.github.shreeharinadig.payforge.bank.SimulatedBankGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Starts the real Spring context to check that the wiring and settings work. */
@SpringBootTest
class PayForgeApplicationTest {

    // Field injection is acceptable in tests. Application code uses constructor injection.
    @Autowired
    private BankGateway bankGateway;

    @Autowired
    private BankSimulatorProperties properties;

    @Test
    void injectsTheSimulatedBankForTheInterface() {
        assertThat(bankGateway).isInstanceOf(SimulatedBankGateway.class);
    }

    @Test
    void readsBankSettingsFromApplicationYml() {
        assertThat(properties.declineAboveMinor()).isEqualTo(10_000_000);
        assertThat(properties.timeoutAmountMinor()).isEqualTo(99_999);
    }
}
