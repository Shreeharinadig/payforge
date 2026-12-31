package io.github.shreeharinadig.payforge.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Plain unit tests. No Spring is started: constructor injection lets us create the class ourselves. */
class SimulatedBankGatewayTest {

    // Small limits keep the test independent of application.yml.
    private final BankGateway bank = new SimulatedBankGateway(new BankSimulatorProperties(1_000, 500, 499));

    private BankResponse charge(long amountMinor) {
        return bank.charge(new BankChargeRequest(UUID.randomUUID(), amountMinor));
    }

    @Test
    void approvesAmountAtTheLimitAndReturnsAReference() {
        BankResponse response = charge(1_000);

        assertThat(response.status()).isEqualTo(BankResponse.Status.APPROVED);
        assertThat(response.reference()).startsWith("SIM-");
        System.out.println(response.reference());
    }

    @Test
    void declinesAmountAboveTheLimit() {
        assertThat(charge(1_001).status()).isEqualTo(BankResponse.Status.DECLINED);
    }

    @Test
    void givesNoDefiniteAnswerForTheTimeoutAmount() {
        BankResponse response = charge(500);

        assertThat(response.status()).isEqualTo(BankResponse.Status.UNKNOWN);
        assertThat(response.reference()).isNull();
    }

    @Test
    void rejectsZeroAndNegativeAmounts() {
        assertThatThrownBy(() -> charge(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> charge(-1)).isInstanceOf(IllegalArgumentException.class);
    }
}
