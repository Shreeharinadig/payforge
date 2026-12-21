package io.github.shreeharinadig.payforge.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.shreeharinadig.payforge.TestDatabase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/** R5: entries balance. R6: ledger rows can never be changed or deleted. */
@SpringBootTest
class LedgerTest {

    @Autowired
    private LedgerService ledger;

    @Autowired
    private TransactionTemplate tx;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private static List<LedgerService.Line> balanced(long amount) {
        return List.of(
                new LedgerService.Line("A", Direction.DEBIT, amount, "INR"),
                new LedgerService.Line("B", Direction.CREDIT, amount, "INR"));
    }

    private UUID post(UUID ref) {
        tx.executeWithoutResult(s -> ledger.post(LedgerType.PAYMENT_CAPTURED, ref, balanced(100)));
        return ref;
    }

    @Test
    void unbalancedEntriesAreRejectedAndNothingIsSaved() {
        var lines = List.of(
                new LedgerService.Line("A", Direction.DEBIT, 100, "INR"),
                new LedgerService.Line("B", Direction.CREDIT, 90, "INR"));

        assertThatThrownBy(() -> tx.executeWithoutResult(
                s -> ledger.post(LedgerType.PAYMENT_CAPTURED, UUID.randomUUID(), lines)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_transaction", Long.class))
                .isZero();
    }

    private void assertRejected(List<LedgerService.Line> lines) {
        assertThatThrownBy(() -> tx.executeWithoutResult(
                s -> ledger.post(LedgerType.PAYMENT_CAPTURED, UUID.randomUUID(), lines)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_transaction", Long.class)).isZero();
    }

    @Test
    void aTransactionNeedsTwoLinesPositiveAmountsAndOneCurrency() {
        assertRejected(List.of(new LedgerService.Line("A", Direction.DEBIT, 100, "INR")));
        assertRejected(List.of(
                new LedgerService.Line("A", Direction.DEBIT, 0, "INR"),
                new LedgerService.Line("B", Direction.CREDIT, 0, "INR")));
        assertRejected(List.of(
                new LedgerService.Line("A", Direction.DEBIT, 100, "INR"),
                new LedgerService.Line("B", Direction.CREDIT, 100, "USD")));
    }

    @Test
    void postingOutsideATransactionFails() {
        assertThatThrownBy(() -> ledger.post(
                LedgerType.PAYMENT_CAPTURED, UUID.randomUUID(), balanced(100)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void sameBusinessEventCannotBePostedTwice() {
        UUID ref = post(UUID.randomUUID());
        assertThatThrownBy(() -> post(ref)).isInstanceOf(DataAccessException.class);
    }

    @Test
    void databaseRefusesToUpdateOrDeleteLedgerRows() {
        post(UUID.randomUUID());

        assertThatThrownBy(() -> jdbc.update("UPDATE ledger_entry SET amount_minor = 1"))
                .hasMessageContaining("cannot be changed");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM ledger_entry"))
                .hasMessageContaining("cannot be changed");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM ledger_transaction"))
                .hasMessageContaining("cannot be changed");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_entry", Long.class))
                .isEqualTo(2);
    }
}
