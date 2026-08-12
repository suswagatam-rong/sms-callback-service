package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SqlConstants;
import com.tcs.sms.callbackservice.model.CersaiBulkSearchEnquiry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Repository;

@Slf4j
@Repository
public class CersaiBulkSearchEnquiryRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public CersaiBulkSearchEnquiryRepository(
            @NonNull NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Nullable
    public CersaiBulkSearchEnquiry findBySmsRefId(
            @NonNull String smsRefId) {

        MapSqlParameterSource parameters =
                new MapSqlParameterSource("smsRefId", smsRefId);

        try {
            return jdbcTemplate.queryForObject(
                    SqlConstants.FIND_CERSAI_BY_SMS_REF_ID,
                    parameters,
                    (rs, rowNum) -> CersaiBulkSearchEnquiry.builder()
                            .smsRefId(rs.getString("SMS_REF_ID"))
                            .mobileNo(rs.getString("MOBILE_NO"))
                            .smsSentStatus(rs.getString("SMS_SENT_STATUS"))
                            .build()
            );
        } catch (EmptyResultDataAccessException ex) {
            log.debug("CERSAI record not found smsRefId={}", smsRefId);
            return null;
        }
    }
}
