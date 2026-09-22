package com.tcs.sms.callbackservice.model;

import lombok.Builder;
import lombok.Value;

import java.sql.Timestamp;

@Value
@Builder
public class CallbackAuditEvent {
    String smsRefId;
    String registeredMobileNumber;
    String mobileNumberReceivedAtCallback;
    boolean mobileNumberMismatch;
    String smsStatus;
    String errorCode;
    String errorDesc;
    Timestamp deliveryTime;
    String smsSentStatusAtCallback;
    boolean sentStatusMismatch;
    String eventType;
    boolean recordFound;
    boolean transactionUpdated;
    String correlationId;
    Timestamp receivedAt;
}
