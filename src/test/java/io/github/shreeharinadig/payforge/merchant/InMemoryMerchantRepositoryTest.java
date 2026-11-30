package io.github.shreeharinadig.payforge.merchant;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.shreeharinadig.payforge.common.error.DuplicateResourceException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.RepeatedTest;

/** Repeated, because a timing bug may not show up on a single run. */
class InMemoryMerchantRepositoryTest {

    private static Merchant merchant(String name, String email) {
        return new Merchant(UUID.randomUUID(), name, email, "INR", Instant.now());
    }

    /** Runs the tasks on separate threads, releasing them all at the same moment. */
    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(5, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @RepeatedTest(20)
    void onlyOneOfManySimultaneousSignupsGetsTheEmail() throws Exception {
        MerchantRepository repository = new InMemoryMerchantRepository();
        List<Callable<Boolean>> signups = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            signups.add(() -> {
                try {
                    repository.create(merchant("Racer", "same@example.com"));
                    return true;
                } catch (DuplicateResourceException expected) {
                    return false;
                }
            });
        }

        assertThat(runTogether(signups)).filteredOn(created -> created).hasSize(1);
        assertThat(repository.findAll()).hasSize(1);
    }

    @RepeatedTest(20)
    void simultaneousUpdatesToDifferentFieldsAreBothKept() throws Exception {
        MerchantRepository repository = new InMemoryMerchantRepository();
        UUID id = repository.create(merchant("Before", "before@example.com")).id();
        List<Callable<Boolean>> updates = List.of(
                () -> repository.update(id, m ->
                        m.withDetails("After", m.email(), m.settlementCurrency())).isPresent(),
                () -> repository.update(id, m ->
                        m.withDetails(m.name(), "after@example.com", m.settlementCurrency())).isPresent());

        runTogether(updates);

        Merchant result = repository.findById(id).orElseThrow();
        assertThat(result.name()).isEqualTo("After");
        assertThat(result.email()).isEqualTo("after@example.com");
    }
}
