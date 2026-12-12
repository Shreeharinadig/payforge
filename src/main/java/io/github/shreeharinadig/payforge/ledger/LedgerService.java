package io.github.shreeharinadig.payforge.ledger;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the double-entry ledger. Every method must run inside a transaction that the caller
 * already started ({@code MANDATORY}). So a payment or refund and its ledger entries are saved
 * together or not at all, and calling this by accident without one fails at once.
 *
 * Accounts used here (simple text names):
 *   BANK_CLEARING          money the bank owes PayForge
 *   MERCHANT_PAYABLE:{id}  money PayForge owes that merchant
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class LedgerService {

    public static final String BANK_CLEARING = "BANK_CLEARING";

    /** One line to be written. */
    public record Line(String account, Direction direction, long amountMinor, String currency) {
    }

    private final LedgerTransactionRepository transactions;
    private final LedgerEntryRepository entries;

    public LedgerService(LedgerTransactionRepository transactions, LedgerEntryRepository entries) {
        this.transactions = transactions;
        this.entries = entries;
    }

    /** The bank approved a payment: the bank owes us, and we owe the merchant. */
    public void recordPaymentCaptured(UUID paymentId, UUID merchantId, long amountMinor, String currency) {
        post(LedgerType.PAYMENT_CAPTURED, paymentId, List.of(
                new Line(BANK_CLEARING, Direction.DEBIT, amountMinor, currency),
                new Line(merchantPayable(merchantId), Direction.CREDIT, amountMinor, currency)));
    }

    /** A refund is the same movement the other way round. */
    public void recordRefund(UUID refundId, UUID merchantId, long amountMinor, String currency) {
        post(LedgerType.REFUND, refundId, List.of(
                new Line(merchantPayable(merchantId), Direction.DEBIT, amountMinor, currency),
                new Line(BANK_CLEARING, Direction.CREDIT, amountMinor, currency)));
    }

    /** Rule R5: refuses a transaction whose debits and credits are not equal. */
    public void post(LedgerType type, UUID referenceId, List<Line> lines) {
        if (lines.size() < 2) {
            throw new IllegalArgumentException("A ledger transaction needs at least two lines");
        }
        long debits = 0;
        long credits = 0;
        for (Line line : lines) {
            if (line.amountMinor() <= 0) {
                throw new IllegalArgumentException("Ledger amounts must be positive");
            }
            if (!line.currency().equals(lines.get(0).currency())) {
                throw new IllegalArgumentException("One ledger transaction uses one currency");
            }
            if (line.direction() == Direction.DEBIT) {
                debits += line.amountMinor();
            } else {
                credits += line.amountMinor();
            }
        }
        if (debits != credits) {
            throw new IllegalArgumentException(
                    "Ledger transaction does not balance: debits " + debits + ", credits " + credits);
        }

        LedgerTransaction transaction = transactions.save(new LedgerTransaction(type, referenceId));
        entries.saveAll(lines.stream()
                .map(line -> new LedgerEntry(transaction.id(), line.account(), line.direction(),
                        line.amountMinor(), line.currency()))
                .toList());
    }

    public static String merchantPayable(UUID merchantId) {
        return "MERCHANT_PAYABLE:" + merchantId;
    }
}
