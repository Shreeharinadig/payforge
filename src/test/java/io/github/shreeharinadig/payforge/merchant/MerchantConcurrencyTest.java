package io.github.shreeharinadig.payforge.merchant;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.shreeharinadig.payforge.TestDatabase;
import io.github.shreeharinadig.payforge.common.error.DuplicateResourceException;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantPatchRequest;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.concurrent.DelegatingSecurityContextCallable;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.support.TransactionTemplate;

/** Checks the database protections against simultaneous requests. */
@SpringBootTest
@WithMockUser(roles = "ADMIN") // the service now asks who is calling
class MerchantConcurrencyTest {

    @Autowired
    private MerchantService service;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    /** Runs the tasks on separate threads, releasing them all at the same moment. */
    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                Callable<T> waitThenRun = () -> {
                    start.await();
                    return task.call();
                };
                // Pool threads do not inherit the logged-in user, so hand it to them.
                futures.add(pool.submit(new DelegatingSecurityContextCallable<>(waitThenRun)));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @RepeatedTest(10)
    void onlyOneOfManySimultaneousSignupsGetsTheEmail() throws Exception {
        List<Callable<Boolean>> signups = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            signups.add(() -> {
                try {
                    service.create(new MerchantRequest("Racer", "same@example.com", "INR"));
                    return true;
                } catch (DuplicateResourceException expected) {
                    return false;
                }
            });
        }

        assertThat(runTogether(signups)).filteredOn(created -> created).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM merchant", Integer.class)).isEqualTo(1);
    }

    @Test
    void theSecondOfTwoOverlappingUpdatesIsRejected() throws Exception {
        UUID id = service.create(new MerchantRequest("Before", "before@example.com", "INR")).id();
        // Both transactions must read the merchant before either one changes it.
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);

        List<Callable<String>> updates = List.of(
                updateAfterBothRead(id, new MerchantPatchRequest("After", null, null), bothHaveRead),
                updateAfterBothRead(id, new MerchantPatchRequest(null, "after@example.com", null), bothHaveRead));

        assertThat(runTogether(updates)).containsExactlyInAnyOrder("saved", "rejected");

        // Exactly one change was stored. The other caller was told, so nothing was lost silently.
        Merchant result = service.get(id);
        boolean nameChanged = result.name().equals("After");
        boolean emailChanged = result.email().equals("after@example.com");
        assertThat(nameChanged ^ emailChanged).isTrue();
    }

    private Callable<String> updateAfterBothRead(UUID id, MerchantPatchRequest change, CyclicBarrier barrier) {
        return () -> {
            try {
                transactions.executeWithoutResult(status -> {
                    service.get(id);
                    await(barrier);
                    service.patch(id, change); // joins this transaction
                });
                return "saved";
            } catch (OptimisticLockingFailureException expected) {
                return "rejected";
            }
        };
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
