package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minimarket.fixtures.M4StockFixture;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class TransactionIsolationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    @BeforeEach
    void setUp() {
        stock.load();
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
        stock.clear();
    }

    @ParameterizedTest
    @CsvSource({"READ_COMMITTED, 4", "REPEATABLE_READ, 10"})
    void secondReadDependsOnIsolation(Isolation isolation, int secondRead) throws Exception {
        CountDownLatch firstReadDone = new CountDownLatch(1);
        CountDownLatch otherCommitted = new CountDownLatch(1);
        Future<List<Integer>> reads = pool.submit(() -> transaction(isolation).execute(status -> {
            int first = quantity();
            firstReadDone.countDown();
            await(otherCommitted);
            return List.of(first, quantity());
        }));

        await(firstReadDone);
        transaction(isolation).executeWithoutResult(status -> setQuantity(4));
        otherCommitted.countDown();

        assertThat(reads.get(30, TimeUnit.SECONDS)).containsExactly(10, secondRead);
    }

    @Test
    void readThenWriteWithoutVersionLosesOneSale() throws Exception {
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);

        List<Integer> updatedRows = runTwice(() -> {
            int quantity = quantity();
            await(bothHaveRead);
            return setQuantity(quantity - 6);
        });

        assertThat(updatedRows).containsExactly(1, 1);
        assertThat(stock.quantity("DM001")).isEqualTo(4);
    }

    @Test
    void conditionalUpdateSellsOnlyOnce() throws Exception {
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);

        List<Integer> updatedRows = runTwice(() -> {
            quantity();
            await(bothHaveRead);
            return jdbc.update("update products set quantity = quantity - 6 where code = 'DM001' and quantity >= 6");
        });

        assertThat(updatedRows).containsExactlyInAnyOrder(1, 0);
        assertThat(stock.quantity("DM001")).isEqualTo(4);
    }

    private List<Integer> runTwice(Supplier<Integer> sale) throws Exception {
        Future<Integer> first = pool.submit(() -> transaction(Isolation.DEFAULT).execute(status -> sale.get()));
        Future<Integer> second = pool.submit(() -> transaction(Isolation.DEFAULT).execute(status -> sale.get()));
        return List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
    }

    private TransactionTemplate transaction(Isolation isolation) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setIsolationLevel(isolation.value());
        return template;
    }

    private int quantity() {
        return jdbc.queryForObject("select quantity from products where code = 'DM001'", Integer.class);
    }

    private int setQuantity(int quantity) {
        return jdbc.update("update products set quantity = ? where code = 'DM001'", quantity);
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(10, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
