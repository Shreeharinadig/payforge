package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The N+1 guard: listing payments must run the same number of SQL statements for any page size. */
class PaymentListQueryCountTest extends PaymentTestSupport {

    @Autowired
    private EntityManagerFactory emf;

    private long statementsForList() throws Exception {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mvc.perform(get("/api/v1/payments?size=50")).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void listRunsTheSameNumberOfStatementsWhetherThereAreThreeOrEightPayments() throws Exception {
        String merchant = createMerchant();
        for (int i = 0; i < 3; i++) {
            pay(createOrder(merchant, 100), key());
        }
        long withThree = statementsForList();

        for (int i = 0; i < 5; i++) {
            pay(createOrder(merchant, 100), key());
        }
        long withEight = statementsForList();

        assertThat(withEight).isEqualTo(withThree);
        assertThat(withEight).isLessThanOrEqualTo(4);
    }
}
