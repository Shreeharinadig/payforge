package io.github.shreeharinadig.payforge.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;

/** Real threads, real database. Proves R2 (pay once), R3 (refund limit) and R4 (idempotency). */
class PaymentConcurrencyTest extends PaymentTestSupport {

    /** Starts all tasks at the same moment and returns their HTTP statuses. */
    private static List<Integer> runTogether(List<Callable<Integer>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> task : tasks) {
                futures.add(pool.submit(() -> {
                    go.await();
                    return task.call();
                }));
            }
            go.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : futures) {
                statuses.add(f.get());
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    @RepeatedTest(3)
    void manyPaymentsForOneOrderOnlyOneWins() throws Exception {
        String orderId = createOrder(1_000);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> pay(orderId, key()).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runTogether(tasks);

        assertThat(statuses.stream().filter(s -> s == 201)).hasSize(1);
        assertThat(statuses.stream().filter(s -> s == 409)).hasSize(7);
        assertThat(count("payment")).isEqualTo(1);
        assertThat(count("ledger_transaction")).isEqualTo(1);
    }

    @RepeatedTest(3)
    void sameKeySentAtOnceCreatesOnePayment() throws Exception {
        String orderId = createOrder(1_000);
        String k = key();
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> pay(orderId, k).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runTogether(tasks);

        assertThat(statuses).allMatch(s -> s == 201);
        assertThat(count("payment")).isEqualTo(1);
        assertThat(count("ledger_transaction")).isEqualTo(1);
    }

    @RepeatedTest(3)
    void concurrentRefundsNeverExceedThePayment() throws Exception {
        String payment = capturedPayment(500);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            tasks.add(() -> refund(payment, 100, key()).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runTogether(tasks);

        assertThat(statuses.stream().filter(s -> s == 201)).hasSize(5);
        assertThat(statuses.stream().filter(s -> s == 422)).hasSize(7);
        assertThat(jdbc.queryForObject("SELECT sum(amount_minor) FROM refund", Long.class))
                .isEqualTo(500);
    }

    @RepeatedTest(3)
    void sameRefundKeySentAtOnceCreatesOneRefund() throws Exception {
        String payment = capturedPayment(500);
        String k = key();
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> refund(payment, 100, k).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runTogether(tasks);

        assertThat(statuses).allMatch(s -> s == 201);
        assertThat(count("refund")).isEqualTo(1);
    }
}
