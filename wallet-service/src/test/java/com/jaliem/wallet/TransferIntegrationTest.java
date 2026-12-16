package com.jaliem.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Runs against real transactions and row locks (H2 in MySQL mode); only RabbitMQ is mocked. */
@SpringBootTest
class TransferIntegrationTest {

    @MockitoBean RabbitTemplate rabbit;
    @Autowired TransferService service;
    @Autowired TransferRepository transfers;

    @Test
    void parallelRequestsWithSameKeyDebitOnlyOnce() throws Exception {
        Wallet a = fundedWallet("100.00");
        Wallet b = service.createWallet("b");

        List<Callable<Transfer>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> service.transfer("same-key", a.getId(), b.getId(), new BigDecimal("30.00")));
        }
        Set<Long> ids = runParallel(calls).stream().map(Transfer::getId).collect(Collectors.toSet());

        assertThat(ids).hasSize(1);
        assertThat(service.getWallet(a.getId()).getBalance()).isEqualByComparingTo("70.00");
        assertThat(service.getWallet(b.getId()).getBalance()).isEqualByComparingTo("30.00");
        assertThat(transfers.findByIdempotencyKey("same-key")).isPresent();
    }

    @Test
    void opposingTransfersDoNotDeadlockAndKeepTotalConstant() throws Exception {
        Wallet a = fundedWallet("500.00");
        Wallet b = fundedWallet("500.00");

        List<Callable<Transfer>> calls = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int n = i;
            calls.add(() -> service.transfer("ab-" + n, a.getId(), b.getId(), new BigDecimal("10.00")));
            calls.add(() -> service.transfer("ba-" + n, b.getId(), a.getId(), new BigDecimal("10.00")));
        }
        runParallel(calls);

        BigDecimal total = service.getWallet(a.getId()).getBalance().add(service.getWallet(b.getId()).getBalance());
        assertThat(total).isEqualByComparingTo("1000.00");
    }

    @Test
    void concurrentTransfersNeverOverdraw() throws Exception {
        Wallet a = fundedWallet("100.00");
        Wallet b = service.createWallet("b");

        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String key = "k-" + i;
            results.add(pool.submit(() -> {
                try {
                    service.transfer(key, a.getId(), b.getId(), new BigDecimal("30.00"));
                    return true;
                } catch (InsufficientFundsException e) {
                    return false;
                }
            }));
        }
        long succeeded = 0;
        for (Future<Boolean> f : results) if (f.get()) succeeded++;
        pool.shutdown();

        assertThat(succeeded).isEqualTo(3); // 100 / 30 = 3 transfers fit, the other 17 are rejected
        assertThat(service.getWallet(a.getId()).getBalance()).isEqualByComparingTo("10.00");
    }

    private Wallet fundedWallet(String amount) {
        Wallet w = service.createWallet("owner");
        service.topUp(w.getId(), new BigDecimal(amount));
        return w;
    }

    private <T> List<T> runParallel(List<Callable<T>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<T> out = new ArrayList<>();
            for (Future<T> f : pool.invokeAll(calls)) out.add(f.get());
            return out;
        } finally {
            pool.shutdown();
        }
    }
}
