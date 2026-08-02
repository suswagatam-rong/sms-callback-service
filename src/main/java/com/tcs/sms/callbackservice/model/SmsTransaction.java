package com.tcs.sms.callbackservice.model;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import lombok.Builder;
import lombok.Value;

import java.sql.Timestamp;

@Value
@Builder
public class SmsTransaction {

    String umid;
    String mobile;
    SmsStatus deliveryStatus;
    String errorCode;
    String errorDesc;
    Timestamp deliveryTime;
    Timestamp callbackReceivedTime;
    Timestamp lastUpdatedTimestamp;
}
