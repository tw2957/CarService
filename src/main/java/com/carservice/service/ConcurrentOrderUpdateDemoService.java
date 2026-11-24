package com.carservice.service;

import com.carservice.domain.RepairOrder;
import com.carservice.repository.RepairOrderRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class ConcurrentOrderUpdateDemoService {
    private static final long TRANSACTION_TIMEOUT_SECONDS = 10;

    private final RepairOrderRepository repository;
    private final TransactionTemplate transactionTemplate;

    public ConcurrentOrderUpdateDemoService(
            RepairOrderRepository repository,
            PlatformTransactionManager transactionManager
    ) {
        this.repository = repository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public void demonstrate(long orderId) {
        CountDownLatch secondTransactionLoaded = new CountDownLatch(1);
        CountDownLatch firstTransactionCommitted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> first = executor.submit(() -> runFirstTransaction(
                    orderId, secondTransactionLoaded, firstTransactionCommitted));
            Future<?> second = executor.submit(() -> runSecondTransaction(
                    orderId, secondTransactionLoaded, firstTransactionCommitted));

            awaitSuccess(first);
            awaitConflict(second, orderId);
        } finally {
            executor.shutdownNow();
        }
    }

    private void runFirstTransaction(
            long orderId,
            CountDownLatch secondTransactionLoaded,
            CountDownLatch firstTransactionCommitted
    ) {
        transactionTemplate.executeWithoutResult(status -> {
            RepairOrder order = findOrder(orderId);
            order.diagnose();
            repository.save(order);
            await(secondTransactionLoaded);
        });
        firstTransactionCommitted.countDown();
    }

    private void runSecondTransaction(
            long orderId,
            CountDownLatch secondTransactionLoaded,
            CountDownLatch firstTransactionCommitted
    ) {
        transactionTemplate.executeWithoutResult(status -> {
            RepairOrder order = findOrder(orderId);
            order.cancel();
            repository.save(order);
            secondTransactionLoaded.countDown();
            await(firstTransactionCommitted);
        });
    }

    private RepairOrder findOrder(long orderId) {
        return repository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(TRANSACTION_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out synchronizing concurrent order updates");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while synchronizing concurrent order updates", exception);
        }
    }

    private static void awaitSuccess(Future<?> transaction) {
        try {
            transaction.get(TRANSACTION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the first order update", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new IllegalStateException("The first concurrent order update failed", exception);
        }
    }

    private static void awaitConflict(Future<?> transaction, long orderId) {
        try {
            transaction.get(TRANSACTION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            throw new IllegalStateException("Concurrent order update was unexpectedly accepted");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the conflicting order update", exception);
        } catch (TimeoutException exception) {
            throw new IllegalStateException("Timed out waiting for the conflicting order update", exception);
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof ObjectOptimisticLockingFailureException conflict) {
                throw new ConcurrentOrderUpdateException(orderId, conflict);
            }
            throw new IllegalStateException("The second concurrent order update failed unexpectedly", exception);
        }
    }
}
