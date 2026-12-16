package io.github.shreeharinadig.payforge;

import org.springframework.jdbc.core.JdbcTemplate;

/** Gives each test empty tables. */
public final class TestDatabase {

    private TestDatabase() {
    }

    public static void empty(JdbcTemplate jdbc) {
        // Safety check: never delete data from the development database.
        String name = jdbc.queryForObject("SELECT current_database()", String.class);
        if (!"payforge_test".equals(name)) {
            throw new IllegalStateException("Refusing to empty database " + name);
        }
        jdbc.execute("TRUNCATE TABLE ledger_entry, ledger_transaction, refund, payment, "
                + "idempotency_record, orders, merchant_credential, merchant, admin_account");
    }
}
