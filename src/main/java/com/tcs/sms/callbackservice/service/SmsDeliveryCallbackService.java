package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.model.LookupResult;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import com.tcs.sms.callbackservice.orchestrator.SmsLookupOrchestrator;
import com.tcs.sms.callbackservice.repository.CallbackAuditRepository;
import com.tcs.sms.callbackservice.repository.DatabaseInstance;
import com.tcs.sms.callbackservice.repository.SmsTransactionRepository;
import com.tcs.sms.callbackservice.util.CorrelationIdHolder;
import com.tcs.sms.callbackservice.util.InputSanitizer;
import com.tcs.sms.callbackservice.util.TimestampParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
public class SmsDeliveryCallbackService {

        private final SmsLookupOrchestrator lookupOrchestrator;
        private final SmsTransactionRepository smsTransactionRepository;
        private final CallbackAuditRepository callbackAuditRepository;
        private final DeliveryStatusProgressionService progressionService;
        private final Executor updateExecutor;
        private final long processingTimeoutMs;

        public SmsDeliveryCallbackService(
                        @NonNull SmsLookupOrchestrator lookupOrchestrator,
                        @NonNull SmsTransactionRepository smsTransactionRepository,
                        @NonNull CallbackAuditRepository callbackAuditRepository,
                        @NonNull DeliveryStatusProgressionService progressionService,
                        @Qualifier("updateExecutor") @NonNull Executor updateExecutor,
                        @Value("${sms.callback.orchestrator.processing-timeout-ms}") long processingTimeoutMs) {

                this.lookupOrchestrator = lookupOrchestrator;
                this.smsTransactionRepository = smsTransactionRepository;
                this.callbackAuditRepository = callbackAuditRepository;
                this.progressionService = progressionService;
                this.updateExecutor = updateExecutor;
                this.processingTimeoutMs = processingTimeoutMs;
        }

        public void processCallback(@NonNull DeliveryCallbackRequest request) {
                Objects.requireNonNull(request, "Delivery callback request must not be null");

                sanitizeRequest(request);
                String correlationId = CorrelationIdHolder.get();
                Timestamp receivedAt = TimestampParser.now();

                log.info("Callback received umid={} status={} correlationId={} receivedAt={}",
                                request.getUmid(), request.getNormalizedSmsStatus(), correlationId, receivedAt);
                log.debug("Callback payload umid={} mobile={} sms_status={} error_code={} error_desc={} delivery_time={} correlationId={}",
                                request.getUmid(),
                                request.getMobile(),
                                request.getNormalizedSmsStatus(),
                                request.getErrorCode(),
                                request.getErrorDesc(),
                                request.getDeliveryTime(),
                                correlationId);

                long processingStartMs = System.currentTimeMillis();
                CompletableFuture<Void> processingFuture = CompletableFuture.runAsync(
                                () -> processCallbackAsync(request, correlationId, receivedAt), updateExecutor);

                try {
                        processingFuture.get(processingTimeoutMs, TimeUnit.MILLISECONDS);
                        log.debug("Callback processing completed umid={} durationMs={} correlationId={}",
                                        request.getUmid(), System.currentTimeMillis() - processingStartMs,
                                        correlationId);
                } catch (TimeoutException ex) {
                        log.warn("Callback processing timed out after {} ms for umid={} correlationId={}",
                                        processingTimeoutMs, request.getUmid(), correlationId);
                } catch (Exception ex) {
                        log.error("Callback processing failed for umid={} correlationId={}",
                                        request.getUmid(), correlationId, ex);
                        throw new IllegalStateException("Callback processing failed", ex);
                }
        }

        private void processCallbackAsync(@NonNull DeliveryCallbackRequest request,
                        @NonNull String correlationId,
                        @NonNull Timestamp receivedAt) {
                log.debug("Starting async callback processing umid={} correlationId={}", request.getUmid(),
                                correlationId);

                LookupResult lookupResult = lookupOrchestrator.locateUmid(request.getUmid());
                boolean recordFound = lookupResult != null && lookupResult.isFound();
                boolean updated = false;
                DatabaseInstance auditDatabase = DatabaseInstance.DB1;
                String sourceDatabaseName = "NONE";

                if (recordFound && lookupResult != null) {
                        DatabaseInstance sourceDatabase = lookupResult.getSourceDatabase();
                        auditDatabase = sourceDatabase != null ? sourceDatabase : DatabaseInstance.DB1;
                        sourceDatabaseName = auditDatabase.name();
                        updated = updateIfRequired(request, lookupResult, receivedAt);
                } else {
                        log.warn("UMID not found across all databases umid={} correlationId={}",
                                        request.getUmid(), correlationId);
                }

                persistAudit(auditDatabase, request, correlationId, recordFound, updated, receivedAt);

                log.info("Callback processed umid={} status={} recordFound={} updated={} sourceDatabase={} correlationId={}",
                                request.getUmid(),
                                request.getNormalizedSmsStatus(),
                                recordFound,
                                updated,
                                sourceDatabaseName,
                                correlationId);
        }

        private boolean updateIfRequired(@NonNull DeliveryCallbackRequest request,
                        @NonNull LookupResult lookupResult,
                        @NonNull Timestamp receivedAt) {
                SmsTransaction existing = Objects.requireNonNull(
                                lookupResult.getTransaction(),
                                "Lookup result transaction must not be null when record is found");

                if (!progressionService.shouldUpdate(existing, request)) {
                        log.info("Skipping duplicate or non-progressive callback umid={} currentStatus={} incomingStatus={} correlationId={}",
                                        request.getUmid(),
                                        existing.getDeliveryStatus() == null ? "NONE"
                                                        : existing.getDeliveryStatus().name(),
                                        request.getNormalizedSmsStatus(),
                                        CorrelationIdHolder.get());
                        return false;
                }

                SmsTransaction updatedTransaction = SmsTransaction.builder()
                                .umid(request.getUmid())
                                .mobile(request.getMobile())
                                .deliveryStatus(request.getSmsStatusEnum())
                                .errorCode(request.getErrorCode())
                                .errorDesc(request.getErrorDesc())
                                .deliveryTime(TimestampParser.parseDeliveryTime(request.getDeliveryTime()))
                                .callbackReceivedTime(receivedAt)
                                .lastUpdatedTimestamp(TimestampParser.now())
                                .build();

                int rowsUpdated = smsTransactionRepository.updateDeliveryStatus(
                                lookupResult.getSourceDatabase(), updatedTransaction);

                if (rowsUpdated == 0) {
                        log.warn("No rows updated for umid={} on database={} correlationId={}",
                                        request.getUmid(), lookupResult.getSourceDatabase(), CorrelationIdHolder.get());
                        return false;
                }

                log.info("Delivery status updated umid={} status={} database={} correlationId={}",
                                request.getUmid(),
                                request.getNormalizedSmsStatus(),
                                lookupResult.getSourceDatabase(),
                                CorrelationIdHolder.get());
                return true;
        }

        private void persistAudit(@NonNull DatabaseInstance databaseInstance,
                        @NonNull DeliveryCallbackRequest request,
                        String correlationId,
                        boolean recordFound,
                        boolean updated,
                        @NonNull Timestamp receivedAt) {
                try {
                        callbackAuditRepository.saveAudit(
                                        databaseInstance, request, correlationId, recordFound, updated, receivedAt);
                } catch (Exception ex) {
                        log.error("Failed to persist callback audit for umid={} correlationId={}",
                                        request.getUmid(), correlationId, ex);
                }
        }

        private void sanitizeRequest(@NonNull DeliveryCallbackRequest request) {
                log.trace("Sanitizing callback request umid={}", request.getUmid());
                request.setUmid(InputSanitizer.sanitize(request.getUmid()));
                request.setMobile(InputSanitizer.sanitize(request.getMobile()));
                request.setSmsStatus(InputSanitizer.sanitize(request.getSmsStatus()));
                request.setErrorCode(InputSanitizer.sanitize(request.getErrorCode()));
                request.setErrorDesc(InputSanitizer.sanitize(request.getErrorDesc()));
                request.setDeliveryTime(InputSanitizer.sanitize(request.getDeliveryTime()));
        }
}
