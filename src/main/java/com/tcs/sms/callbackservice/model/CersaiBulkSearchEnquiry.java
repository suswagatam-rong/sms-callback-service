package com.tcs.sms.callbackservice.model;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class CersaiBulkSearchEnquiry {
    String smsRefId;
    String mobileNo;
    String smsSentStatus;
}
