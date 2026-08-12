package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.model.CersaiBulkSearchEnquiry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CersaiBulkSearchEnquiryRepositoryTest {

    @Mock
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Test
    void shouldReturnCersaiRecord() {

        CersaiBulkSearchEnquiryRepository repository =
                new CersaiBulkSearchEnquiryRepository(
                        jdbcTemplate
                );

        CersaiBulkSearchEnquiry expected =
                CersaiBulkSearchEnquiry.builder()
                        .smsRefId("UMID-123")
                        .mobileNo("9876543210")
                        .smsSentStatus("Y")
                        .build();

        when(
                jdbcTemplate.queryForObject(
                        any(String.class),
                        any(MapSqlParameterSource.class),
                        any(RowMapper.class)
                )
        )
                .thenReturn(expected);

        CersaiBulkSearchEnquiry actual =
                repository.findBySmsRefId("UMID-123");

        assertEquals(
                expected,
                actual
        );

        verify(jdbcTemplate)
                .queryForObject(
                        any(String.class),
                        any(MapSqlParameterSource.class),
                        any(RowMapper.class)
                );
    }

    @Test
    void shouldReturnNullWhenCersaiRecordDoesNotExist() {

        CersaiBulkSearchEnquiryRepository repository =
                new CersaiBulkSearchEnquiryRepository(
                        jdbcTemplate
                );

        when(
                jdbcTemplate.queryForObject(
                        any(String.class),
                        any(MapSqlParameterSource.class),
                        any(RowMapper.class)
                )
        )
                .thenThrow(
                        new org.springframework.dao.EmptyResultDataAccessException(
                                1
                        )
                );

        assertNull(
                repository.findBySmsRefId("UNKNOWN")
        );
    }
}
