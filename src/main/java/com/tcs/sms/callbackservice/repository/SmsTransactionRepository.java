package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.constants.SqlConstants;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Repository;

import java.util.Objects;

@Slf4j
@Repository
public class SmsTransactionRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public SmsTransactionRepository(
            @NonNull NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Keeps SMS_TRANSACTION at the latest state according to DELIVERY_TIME.
     * Every callback is still recorded in the audit table.
     *
     * @return true when a row was inserted/updated, false when the
     *         incoming event was older than the stored latest event.
     */
    public boolean upsertLatest(@NonNull SmsTransaction transaction) {

        SmsStatus status = Objects.requireNonNull(
                transaction.getSmsStatus(),
                "SMS status must not be null"
        );

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("smsRefId", transaction.getSmsRefId())
                .addValue("mobileNo", transaction.getMobileNo())
                .addValue("smsStatus", status.name())
                .addValue("errorCode", transaction.getErrorCode())
                .addValue("errorDesc", transaction.getErrorDesc())
                .addValue("deliveryTime", transaction.getDeliveryTime())
                .addValue("callbackReceivedTime", transaction.getCallbackReceivedTime())
                .addValue("lastUpdatedTimestamp", transaction.getLastUpdatedTimestamp());

        int rowsAffected = jdbcTemplate.update(
                SqlConstants.UPSERT_SMS_TRANSACTION,
                parameters
        );

        boolean updated = rowsAffected > 0;

        log.info(
                "SMS transaction upsert completed smsRefId={} status={} updated={}",
                transaction.getSmsRefId(),
                status,
                updated
        );

        return updated;
    }
}
