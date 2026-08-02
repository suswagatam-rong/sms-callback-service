package com.tcs.sms.callbackservice.model;

import com.tcs.sms.callbackservice.repository.DatabaseInstance;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class LookupResult {

    DatabaseInstance sourceDatabase;
    SmsTransaction transaction;
    boolean found;

    public static LookupResult notFound(DatabaseInstance sourceDatabase) {
        return LookupResult.builder()
                .sourceDatabase(sourceDatabase)
                .found(false)
                .build();
    }

    public static LookupResult found(DatabaseInstance sourceDatabase, SmsTransaction transaction) {
        return LookupResult.builder()
                .sourceDatabase(sourceDatabase)
                .transaction(transaction)
                .found(true)
                .build();
    }
}
