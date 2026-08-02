package com.tcs.sms.callbackservice.orchestrator;

import com.tcs.sms.callbackservice.model.LookupResult;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import com.tcs.sms.callbackservice.repository.DatabaseInstance;
import com.tcs.sms.callbackservice.repository.SmsTransactionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Component
public class SmsLookupOrchestrator {

    private final SmsTransactionRepository smsTransactionRepository;
    private final Executor lookupExecutor;
    private final long lookupTimeoutMs;

    public SmsLookupOrchestrator(
            @NonNull SmsTransactionRepository smsTransactionRepository,
            @Qualifier("lookupExecutor") @NonNull Executor lookupExecutor,
            @Value("${sms.callback.orchestrator.lookup-timeout-ms}") long lookupTimeoutMs) {

        this.smsTransactionRepository = smsTransactionRepository;
        this.lookupExecutor = lookupExecutor;
        this.lookupTimeoutMs = lookupTimeoutMs;
    }

    @Nullable
    public LookupResult locateUmid(@NonNull String umid) {
        log.debug("Starting parallel UMID lookup umid={} timeoutMs={} databaseCount={}",
                umid, lookupTimeoutMs, DatabaseInstance.values().length);

        List<CompletableFuture<LookupResult>> futures = new ArrayList<>();
        CompletableFuture<LookupResult> firstHit = new CompletableFuture<>();

        for (DatabaseInstance databaseInstance : DatabaseInstance.values()) {
            CompletableFuture<LookupResult> future = CompletableFuture.supplyAsync(
                    () -> lookupInDatabase(databaseInstance, umid), lookupExecutor)
                    .whenComplete((result, throwable) -> {
                        if (throwable != null) {
                            log.debug("Lookup task failed on database={} umid={}", databaseInstance, umid, throwable);
                            return;
                        }
                        if (result.isFound()) {
                            firstHit.complete(result);
                        }
                    });
            futures.add(future);
        }

        CompletableFuture<Void> allLookups = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0]));

        LookupResult firstMatch = null;
        try {
            firstMatch = firstHit.get(lookupTimeoutMs, TimeUnit.MILLISECONDS);
            log.debug("UMID found within timeout umid={}", umid);
        } catch (TimeoutException ex) {
            log.warn("Parallel UMID lookup timed out after {} ms for umid={}", lookupTimeoutMs, umid);
        } catch (Exception ex) {
            log.error("Parallel UMID lookup failed for umid={}", umid, ex);
        } finally {
            cancelPendingLookups(futures, umid);
        }

        if (firstMatch != null) {
            log.info("UMID located umid={} sourceDatabase={}", umid, firstMatch.getSourceDatabase());
            return firstMatch;
        }

        if (allLookups.isDone()) {
            for (CompletableFuture<LookupResult> future : futures) {
                try {
                    LookupResult result = future.get();
                    if (result.isFound()) {
                        log.info("UMID located umid={} sourceDatabase={}", umid, result.getSourceDatabase());
                        return result;
                    }
                } catch (Exception ex) {
                    log.debug("Lookup task failed while aggregating final results for umid={}", umid, ex);
                }
            }
        }

        if (firstMatch == null) {
            log.warn("UMID not found in any database after parallel lookup umid={}", umid);
        }

        return firstMatch;
    }

    private void cancelPendingLookups(List<CompletableFuture<LookupResult>> futures, String umid) {
        for (CompletableFuture<LookupResult> future : futures) {
            if (!future.isDone()) {
                future.cancel(true);
                log.debug("Cancelled pending lookup task umid={}", umid);
            }
        }
    }

    @NonNull
    private LookupResult lookupInDatabase(@NonNull DatabaseInstance databaseInstance, @NonNull String umid) {
        long startTimeMs = System.currentTimeMillis();
        try {
            SmsTransaction transaction = smsTransactionRepository.findByUmid(databaseInstance, umid);
            long durationMs = System.currentTimeMillis() - startTimeMs;
            if (transaction != null) {
                log.debug("Lookup hit database={} umid={} durationMs={}", databaseInstance, umid, durationMs);
                return LookupResult.found(databaseInstance, transaction);
            }
            log.debug("Lookup miss database={} umid={} durationMs={}", databaseInstance, umid, durationMs);
            return LookupResult.notFound(databaseInstance);
        } catch (Exception ex) {
            log.error("Database lookup failed on {} for umid={} durationMs={}",
                    databaseInstance, umid, System.currentTimeMillis() - startTimeMs, ex);
            return LookupResult.notFound(databaseInstance);
        }
    }
}
