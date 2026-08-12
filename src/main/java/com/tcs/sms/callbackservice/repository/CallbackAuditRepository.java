package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SqlConstants;
import com.tcs.sms.callbackservice.model.CallbackAuditEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Repository;

@Slf4j
@Repository
public class CallbackAuditRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public CallbackAuditRepository(
            @NonNull NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(@NonNull CallbackAuditEvent event) {

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("smsRefId", event.getSmsRefId())
                .addValue("mobileNo", event.getMobileNo())
                .addValue("smsStatus", event.getSmsStatus())
                .addValue("errorCode", event.getErrorCode())
                .addValue("errorDesc", event.getErrorDesc())
                .addValue("deliveryTime", event.getDeliveryTime())
                .addValue("smsSentStatusAtCallback", event.getSmsSentStatusAtCallback())
                .addValue("sentStatusMismatch", event.isSentStatusMismatch() ? "Y" : "N")
                .addValue("eventType", event.getEventType())
                .addValue("recordFound", event.isRecordFound() ? "Y" : "N")
                .addValue("transactionUpdated", event.isTransactionUpdated() ? "Y" : "N")
                .addValue("correlationId", event.getCorrelationId())
                .addValue("receivedAt", event.getReceivedAt());

        jdbcTemplate.update(
                SqlConstants.INSERT_CALLBACK_AUDIT,
                parameters
        );

        log.debug(
                "Callback audit persisted smsRefId={} eventType={}",
                event.getSmsRefId(),
                event.getEventType()
        );
    }
}
