package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.constants.SqlConstants;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.util.Objects;

@Slf4j
@Repository
public class SmsTransactionRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public SmsTransactionRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Keeps SMS_TRANSACTION at the latest state according to DELIVERY_TIME. Every
     * callback is still recorded in the audit table.
     *
     * @return true when a row was inserted/updated, false when the incoming event
     *         was older than the stored latest event.
     */
    public boolean upsertLatest(SmsTransaction transaction) {
        SmsStatus incomingStatus = Objects.requireNonNull(transaction.getSmsStatus(), "SMS status must not be null");
        String smsRefId = transaction.getSmsRefId();

        SmsStatus currentStatus = getCurrentStatusFromDb(smsRefId);

        if (currentStatus != null && !incomingStatus.isEqualOrHigherPriorityThan(currentStatus)) {
            log.warn(
                    "Skipping update for smsRefId={}. Incoming status [{}] (priority {}) is lower than current status [{}] (priority {}).",
                    smsRefId, incomingStatus, incomingStatus.getPriority(), currentStatus, currentStatus.getPriority());
            return false;
        }

        MapSqlParameterSource parameters = new MapSqlParameterSource().addValue("smsRefId", transaction.getSmsRefId())
                .addValue("registeredMobileNo", transaction.getRegisteredMobileNumber())
                .addValue("callbackMobileNo", transaction.getMobileNumberReceivedAtCallback())
                .addValue("mobileNumberMismatch", transaction.isMobileNumberMismatch() ? "Y" : "N")
                .addValue("smsStatus", incomingStatus.name()).addValue("errorCode", transaction.getErrorCode())
                .addValue("errorDesc", transaction.getErrorDesc())
                .addValue("deliveryTime", transaction.getDeliveryTime())
                .addValue("callbackReceivedTime", transaction.getCallbackReceivedTime())
                .addValue("lastUpdatedTimestamp", transaction.getLastUpdatedTimestamp());

        // Try UPDATE first
        int rowsUpdated = jdbcTemplate.update(SqlConstants.UPDATE_SMS_TRANSACTION, parameters);
        if (rowsUpdated > 0) {
            log.info("SMS transaction updated smsRefId={} status={}", transaction.getSmsRefId(), incomingStatus);
            return true;
        }

        // If no rows updated, try INSERT with retry logic
        int maxRetries = 3;
        int retryCount = 0;
        long backoffMs = 100;

        while (retryCount < maxRetries) {
            try {
                jdbcTemplate.update(SqlConstants.INSERT_SMS_TRANSACTION, parameters);
                log.info("SMS transaction inserted smsRefId={} status={} attempt={}", transaction.getSmsRefId(),
                        incomingStatus, retryCount + 1);
                return true;
            } catch (DataIntegrityViolationException e) {
                retryCount++;
                Throwable cause = e.getRootCause();
                if (cause instanceof SQLException) {
                    SQLException sqlEx = (SQLException) cause;
                    if (sqlEx.getErrorCode() == 1) { // ORA-00001
                        if (retryCount >= maxRetries) {
                            log.warn(
                                    "Insert failed after {} retries due to unique constraint violation smsRefId={} error={}",
                                    retryCount, transaction.getSmsRefId(), sqlEx.getMessage());
                            return false;
                        }
                        log.debug("Race condition detected on insert smsRefId={} retry={}/{}, backing off {}ms",
                                transaction.getSmsRefId(), retryCount, maxRetries, backoffMs);
                    } else {
                        log.error("Insert failed due to constraint violation (non-retryable) smsRefId={} error={}",
                                transaction.getSmsRefId(), sqlEx.getMessage());
                        return false;
                    }
                } else {
                    log.error("Insert failed due to data integrity violation smsRefId={}", transaction.getSmsRefId(),
                            e);
                    return false;
                }
            } catch (TransientDataAccessResourceException e) {
                retryCount++;
                if (retryCount >= maxRetries) {
                    log.error("Insert failed after {} retries due to transient database error smsRefId={}", retryCount,
                            transaction.getSmsRefId(), e);
                    return false;
                }
                backoffMs = Math.min(backoffMs * 2, 2000);
                log.warn("Transient database error smsRefId={} retry={}/{}, backing off {}ms",
                        transaction.getSmsRefId(), retryCount, maxRetries, backoffMs);
            } catch (Exception e) {
                log.error("Insert failed due to unexpected error smsRefId={}", transaction.getSmsRefId(), e);
                return false;
            }

            try {
                Thread.sleep(backoffMs);
                backoffMs = Math.min(backoffMs * 2, 2000);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                log.warn("Insert retry interrupted smsRefId={}", transaction.getSmsRefId());
                return false;
            }
        }
        return false;
    }

    private SmsStatus getCurrentStatusFromDb(String smsRefId) {
        try {
            String statusStr = jdbcTemplate.queryForObject(
                    "SELECT sms_status FROM SMS_TRANSACTION WHERE sms_ref_id = :smsRefId",
                    new MapSqlParameterSource("smsRefId", smsRefId), String.class);

            if (statusStr != null) {
                log.debug("Retrieved current status [{}] for smsRefId={}", statusStr, smsRefId);
                return SmsStatus.fromValue(statusStr);
            }
            return null;
        } catch (EmptyResultDataAccessException e) {
            log.debug("No existing record found for smsRefId={}. Proceeding with insert.", smsRefId);
            return null;
        } catch (Exception e) {
            log.error("Error fetching current status for smsRefId={}. Defaulting to allow update.", smsRefId, e);
            return null;
        }
    }
}
