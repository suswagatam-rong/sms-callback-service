package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.model.CallbackAuditEvent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Timestamp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CallbackAuditRepositoryTest {

    @Mock
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Test
    void shouldPersistCompleteAuditEvent() {

        CallbackAuditRepository repository =
                new CallbackAuditRepository(
                        jdbcTemplate
                );

        Timestamp deliveryTime =
                Timestamp.valueOf(
                        "2026-08-12 18:00:00"
                );

        Timestamp receivedAt =
                Timestamp.valueOf(
                        "2026-08-12 18:01:00"
                );

        CallbackAuditEvent event =
                CallbackAuditEvent.builder()
                        .smsRefId("UMID-123")
                        .mobileNo("9876543210")
                        .smsStatus("DELIVERED")
                        .errorCode("000")
                        .errorDesc("SUCCESS")
                        .deliveryTime(deliveryTime)
                        .smsSentStatusAtCallback("N")
                        .sentStatusMismatch(true)
                        .eventType("SENT_STATUS_MISMATCH")
                        .recordFound(true)
                        .transactionUpdated(true)
                        .correlationId("CORR-123")
                        .receivedAt(receivedAt)
                        .build();

        repository.save(event);

        ArgumentCaptor<MapSqlParameterSource> captor =
                ArgumentCaptor.forClass(
                        MapSqlParameterSource.class
                );

        verify(jdbcTemplate)
                .update(
                        any(String.class),
                        captor.capture()
                );

        MapSqlParameterSource parameters =
                captor.getValue();

        assertEquals(
                "UMID-123",
                parameters.getValue("smsRefId")
        );

        assertEquals(
                "9876543210",
                parameters.getValue("mobileNo")
        );

        assertEquals(
                "DELIVERED",
                parameters.getValue("smsStatus")
        );

        assertEquals(
                "N",
                parameters.getValue(
                        "smsSentStatusAtCallback"
                )
        );

        assertEquals(
                "Y",
                parameters.getValue(
                        "sentStatusMismatch"
                )
        );

        assertEquals(
                "SENT_STATUS_MISMATCH",
                parameters.getValue("eventType")
        );

        assertEquals(
                "Y",
                parameters.getValue("recordFound")
        );

        assertEquals(
                "Y",
                parameters.getValue(
                        "transactionUpdated"
                )
        );

        assertEquals(
                "CORR-123",
                parameters.getValue("correlationId")
        );
    }
}
