package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.constants.SqlConstants;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

@Slf4j
@Repository
public class SmsTransactionRepository {

    private final JdbcTemplateRegistry jdbcTemplateRegistry;

    public SmsTransactionRepository(@NonNull JdbcTemplateRegistry jdbcTemplateRegistry) {
        this.jdbcTemplateRegistry = jdbcTemplateRegistry;
    }

    @Nullable
    public SmsTransaction findByUmid(@NonNull DatabaseInstance databaseInstance, @NonNull String umid) {
        log.debug("Looking up SMS transaction database={} umid={}", databaseInstance, umid);
        NamedParameterJdbcTemplate jdbcTemplate = jdbcTemplateRegistry.getRequired(databaseInstance);
        MapSqlParameterSource params = new MapSqlParameterSource("umid", umid);

        try {
            SmsTransaction transaction = jdbcTemplate.queryForObject(SqlConstants.FIND_BY_UMID, params, this::mapRow);
            log.debug("SMS transaction found database={} umid={} currentStatus={}",
                    databaseInstance,
                    umid,
                    transaction == null || transaction.getDeliveryStatus() == null
                            ? "NONE"
                            : transaction.getDeliveryStatus().name());
            return transaction;
        } catch (EmptyResultDataAccessException ex) {
            log.debug("SMS transaction not found database={} umid={}", databaseInstance, umid);
            return null;
        }
    }

    public int updateDeliveryStatus(@NonNull DatabaseInstance databaseInstance,
                                    @NonNull SmsTransaction transaction) {
        log.debug("Updating delivery status database={} umid={} newStatus={}",
                databaseInstance,
                transaction.getUmid(),
                transaction.getDeliveryStatus() == null ? "NONE" : transaction.getDeliveryStatus().name());

        SmsStatus deliveryStatus = Objects.requireNonNull(
                transaction.getDeliveryStatus(),
                "Delivery status must not be null for update");

        NamedParameterJdbcTemplate jdbcTemplate = jdbcTemplateRegistry.getRequired(databaseInstance);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("umid", transaction.getUmid())
                .addValue("deliveryStatus", deliveryStatus.name())
                .addValue("errorCode", transaction.getErrorCode())
                .addValue("errorDesc", transaction.getErrorDesc())
                .addValue("deliveryTime", transaction.getDeliveryTime())
                .addValue("callbackReceivedTime", transaction.getCallbackReceivedTime())
                .addValue("lastUpdatedTimestamp", transaction.getLastUpdatedTimestamp());

        int rowsUpdated = jdbcTemplate.update(SqlConstants.UPDATE_DELIVERY_STATUS, params);
        log.info("Delivery status update completed database={} umid={} rowsUpdated={}",
                databaseInstance, transaction.getUmid(), rowsUpdated);
        return rowsUpdated;
    }

    @NonNull
    private SmsTransaction mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {
        return SmsTransaction.builder()
                .umid(rs.getString("UMID"))
                .mobile(rs.getString("MOBILE"))
                .deliveryStatus(SmsStatus.fromValue(rs.getString("DELIVERY_STATUS")))
                .errorCode(rs.getString("ERROR_CODE"))
                .errorDesc(rs.getString("ERROR_DESC"))
                .deliveryTime(rs.getTimestamp("DELIVERY_TIME"))
                .callbackReceivedTime(rs.getTimestamp("CALLBACK_RECEIVED_TIME"))
                .lastUpdatedTimestamp(rs.getTimestamp("LAST_UPDATED_TIMESTAMP"))
                .build();
    }
}
