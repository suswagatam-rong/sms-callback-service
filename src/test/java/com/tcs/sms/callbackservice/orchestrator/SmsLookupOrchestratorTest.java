package com.tcs.sms.callbackservice.orchestrator;

import com.tcs.sms.callbackservice.model.LookupResult;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import com.tcs.sms.callbackservice.repository.DatabaseInstance;
import com.tcs.sms.callbackservice.repository.SmsTransactionRepository;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SmsLookupOrchestratorTest {

    private final SmsTransactionRepository repository = mock(SmsTransactionRepository.class);
    private final Executor sameThreadExecutor = Runnable::run;
    private final SmsLookupOrchestrator orchestrator = new SmsLookupOrchestrator(repository, sameThreadExecutor, 250);

    @Test
    void shouldReturnFirstFoundLookupResult() {
        SmsTransaction transaction = SmsTransaction.builder()
                .umid("UMID-123")
                .build();

        when(repository.findByUmid(eq(DatabaseInstance.DB1), any())).thenReturn(null);
        when(repository.findByUmid(eq(DatabaseInstance.DB2), any())).thenReturn(transaction);
        when(repository.findByUmid(eq(DatabaseInstance.DB3), any())).thenReturn(null);
        when(repository.findByUmid(eq(DatabaseInstance.DB4), any())).thenReturn(null);

        LookupResult lookupResult = orchestrator.locateUmid("UMID-123");

        assertNotNull(lookupResult);
        assertEquals(DatabaseInstance.DB2, lookupResult.getSourceDatabase());
        assertEquals(transaction, lookupResult.getTransaction());
    }

    @Test
    void shouldIgnoreLookupExceptionsAndReturnValidResult() {
        SmsTransaction transaction = SmsTransaction.builder()
                .umid("UMID-456")
                .build();

        when(repository.findByUmid(eq(DatabaseInstance.DB1), any())).thenThrow(new RuntimeException("DB1 failure"));
        when(repository.findByUmid(eq(DatabaseInstance.DB2), any())).thenReturn(transaction);
        when(repository.findByUmid(eq(DatabaseInstance.DB3), any())).thenReturn(null);
        when(repository.findByUmid(eq(DatabaseInstance.DB4), any())).thenReturn(null);

        LookupResult lookupResult = orchestrator.locateUmid("UMID-456");

        assertNotNull(lookupResult);
        assertEquals(DatabaseInstance.DB2, lookupResult.getSourceDatabase());
        assertEquals(transaction, lookupResult.getTransaction());
    }

    @Test
    void shouldReturnNullWhenNoDatabaseMatches() {
        when(repository.findByUmid(any(DatabaseInstance.class), any())).thenReturn(null);

        LookupResult lookupResult = orchestrator.locateUmid("UNKNOWN-UMID");

        assertNull(lookupResult);
    }
}
