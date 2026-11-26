package io.github.shreeharinadig.payforge.bank;

/**
 * The bank's answer. UNKNOWN matters: a timeout does not tell us whether money moved.
 *
 * @param status    what the bank said, or UNKNOWN if there was no definite answer
 * @param reference the bank's reference, present only when approved
 */
public record BankResponse(Status status, String reference) {

    public enum Status { APPROVED, DECLINED, UNKNOWN }
}
