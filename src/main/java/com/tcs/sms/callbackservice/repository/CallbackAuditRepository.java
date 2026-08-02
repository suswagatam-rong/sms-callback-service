package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SqlConstants;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;

@Slf4j
@Repository
public class CallbackAuditRepository {

    private final JdbcTemplateRegistry jdbcTemplateRegistry;

    public CallbackAuditRepository(@NonNull JdbcTemplateRegistry jdbcTemplateRegistry) {
        this.jdbcTemplateRegistry = jdbcTemplateRegistry;
    }

    public void saveAudit(@NonNull DatabaseInstance databaseInstance,
                          @NonNull DeliveryCallbackRequest request,
                          @Nullable String correlationId,
                          boolean recordFound,
                          boolean updated,
                          @NonNull Timestamp receivedAt) {
        log.debug("Persisting callback audit database={} umid={} recordFound={} updated={} correlationId={}",
                databaseInstance, request.getUmid(), recordFound, updated, correlationId);

        NamedParameterJdbcTemplate jdbcTemplate = jdbcTemplateRegistry.getRequired(databaseInstance);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("umid", request.getUmid())
                .addValue("smsStatus", request.getNormalizedSmsStatus())
                .addValue("errorCode", request.getErrorCode())
                .addValue("errorDesc", request.getErrorDesc())
                .addValue("deliveryTime", request.getDeliveryTime())
                .addValue("correlationId", correlationId)
                .addValue("sourceDatabase", databaseInstance.name())
                .addValue("recordFound", recordFound ? "Y" : "N")
                .addValue("updated", updated ? "Y" : "N")
                .addValue("receivedAt", receivedAt);

        int rowsInserted = jdbcTemplate.update(SqlConstants.INSERT_CALLBACK_AUDIT, params);
        log.info("Callback audit persisted database={} umid={} rowsInserted={} correlationId={}",
                databaseInstance, request.getUmid(), rowsInserted, correlationId);
    }
}
