package com.tcs.sms.callbackservice.repository;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.model.SmsTransaction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Timestamp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmsTransactionRepositoryTest {

    @Mock
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Test
    void shouldReturnTrueWhenTransactionIsInsertedOrUpdated() {

        SmsTransactionRepository repository =
                new SmsTransactionRepository(
                        jdbcTemplate
                );

        when(
                jdbcTemplate.update(
                        any(String.class),
                        any(MapSqlParameterSource.class)
                )
        )
                .thenReturn(1);

        SmsTransaction transaction =
                transaction(
                        SmsStatus.DELIVERED
                );

        boolean result =
                repository.upsertLatest(transaction);

        assertEquals(
                true,
                result
        );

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
                "000",
                parameters.getValue("errorCode")
        );
    }

    @Test
    void shouldReturnFalseWhenNoTransactionWasUpdated() {

        SmsTransactionRepository repository =
                new SmsTransactionRepository(
                        jdbcTemplate
                );

        when(
                jdbcTemplate.update(
                        any(String.class),
                        any(MapSqlParameterSource.class)
                )
        )
                .thenReturn(0);

        assertEquals(
                false,
                repository.upsertLatest(
                        transaction(SmsStatus.SENT)
                )
        );
    }

    @Test
    void shouldRejectTransactionWithoutStatus() {

        SmsTransactionRepository repository =
                new SmsTransactionRepository(
                        jdbcTemplate
                );

        SmsTransaction transaction =
                SmsTransaction.builder()
                        .smsRefId("UMID-123")
                        .mobileNo("9876543210")
                        .smsStatus(null)
                        .deliveryTime(
                                Timestamp.valueOf(
                                        "2026-08-12 18:00:00"
                                )
                        )
                        .callbackReceivedTime(
                                Timestamp.valueOf(
                                        "2026-08-12 18:01:00"
                                )
                        )
                        .lastUpdatedTimestamp(
                                Timestamp.valueOf(
                                        "2026-08-12 18:01:00"
                                )
                        )
                        .build();

        assertThrows(
                NullPointerException.class,
                () -> repository.upsertLatest(transaction)
        );
    }

    private SmsTransaction transaction(
            SmsStatus status) {

        return SmsTransaction.builder()
                .smsRefId("UMID-123")
                .mobileNo("9876543210")
                .smsStatus(status)
                .errorCode("000")
                .errorDesc("SUCCESS")
                .deliveryTime(
                        Timestamp.valueOf(
                                "2026-08-12 18:00:00"
                        )
                )
                .callbackReceivedTime(
                        Timestamp.valueOf(
                                "2026-08-12 18:01:00"
                        )
                )
                .lastUpdatedTimestamp(
                        Timestamp.valueOf(
                                "2026-08-12 18:01:00"
                        )
                )
                .build();
    }
}
