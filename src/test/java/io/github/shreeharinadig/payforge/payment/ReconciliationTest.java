package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.shreeharinadig.payforge.bank.BankResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/** The job that asks the bank about unfinished payments. */
@TestPropertySource(properties = {
        "payforge.reconciliation.enabled=false", "payforge.reconciliation.batch-size=1"})
class ReconciliationTest extends PaymentTestSupport {

    @Autowired
    private ReconciliationJob job;

    @Autowired
    private PaymentService service;

    private String unknownPayment() throws Exception {
        return idFrom(pay(createOrder(99_999), key()));
    }

    private void makeOld(String paymentId) {
        jdbc.update("UPDATE payment SET created_at = now() - interval '10 minutes' WHERE id = ?::uuid",
                paymentId);
    }

    private String statusOf(String paymentId) {
        return jdbc.queryForObject("SELECT status FROM payment WHERE id = ?::uuid", String.class,
                paymentId);
    }

    /** Gives the payment an id the bank has never seen. */
    private String forgottenByTheBank(String paymentId) {
        String unseen = UUID.randomUUID().toString();
        jdbc.update("UPDATE payment SET id = ?::uuid WHERE id = ?::uuid", unseen, paymentId);
        return unseen;
    }

    @Test
    void anOldUnknownPaymentIsResolved() throws Exception {
        String id = unknownPayment();
        makeOld(id);

        assertThat(job.run()).isEqualTo(1);

        assertThat(statusOf(id)).isEqualTo("CAPTURED");
        assertThat(count("ledger_entry")).isEqualTo(2);
        assertThat(job.run()).isZero();
    }

    @Test
    void aYoungPaymentIsLeftAlone() throws Exception {
        String id = unknownPayment();

        assertThat(job.run()).isZero();
        assertThat(statusOf(id)).isEqualTo("UNKNOWN");
    }

    @Test
    void aStuckProcessingPaymentIsSettled() throws Exception {
        String id = unknownPayment();
        jdbc.update("UPDATE payment SET status = 'PROCESSING' WHERE id = ?::uuid", id);
        makeOld(id);

        job.run();

        assertThat(statusOf(id)).isEqualTo("CAPTURED");
    }

    @Test
    void aStuckPaymentTheBankNeverSawBecomesUnknownNotFailed() throws Exception {
        String id = unknownPayment();
        jdbc.update("UPDATE payment SET status = 'PROCESSING' WHERE id = ?::uuid", id);
        String unseen = forgottenByTheBank(id);
        makeOld(unseen);

        job.run();

        assertThat(statusOf(unseen)).isEqualTo("UNKNOWN");
        assertThat(count("ledger_entry")).isZero();
    }

    @Test
    void aPaymentTheBankCannotAnswerForDoesNotBlockTheOthers() throws Exception {
        String hopeless = forgottenByTheBank(unknownPayment());
        makeOld(hopeless);
        String waiting = unknownPayment();
        jdbc.update("UPDATE payment SET created_at = now() - interval '5 minutes' WHERE id = ?::uuid",
                waiting);

        job.run(); // the batch holds one payment: the older, hopeless one
        job.run();

        assertThat(statusOf(waiting)).isEqualTo("CAPTURED");
    }

    @Test
    void aLateFirstAnswerAfterReconciliationChangesNothing() throws Exception {
        String id = unknownPayment();
        makeOld(id);
        job.run();

        service.record(UUID.fromString(id), new BankResponse(BankResponse.Status.DECLINED, null));

        assertThat(statusOf(id)).isEqualTo("CAPTURED");
        assertThat(count("ledger_transaction")).isEqualTo(1);
    }
}
