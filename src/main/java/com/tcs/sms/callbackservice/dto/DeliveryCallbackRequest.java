package com.tcs.sms.callbackservice.dto;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class DeliveryCallbackRequest {

    @NotBlank(message = "Missing mandatory parameter umid")
    @Size(max = 100, message = "umid must not exceed 100 characters")
    private String umid;

    @Pattern(
            regexp = "^[0-9]{10,15}$",
            message = "mobile must be numeric and between 10 and 15 digits"
    )
    private String mobile;

    @NotBlank(message = "Missing mandatory parameter sms_status")
    @Pattern(
            regexp = "^(?i)(SUBMITTED|SENT|DELIVERED|FAILED|EXPIRED|REJECTED)$",
            message = "sms_status must be one of SUBMITTED, SENT, DELIVERED, FAILED, EXPIRED, REJECTED"
    )
    private String smsStatus;

    @NotBlank(message = "Missing mandatory parameter error_code")
    @Size(max = 20, message = "error_code must not exceed 20 characters")
    private String errorCode;

    @NotBlank(message = "Missing mandatory parameter error_desc")
    @Size(max = 500, message = "error_desc must not exceed 500 characters")
    private String errorDesc;

    @NotBlank(message = "Missing mandatory parameter delivery_time")
    @Pattern(
            regexp = "^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$",
            message = "delivery_time must be in format yyyy-MM-dd HH:mm:ss"
    )
    private String deliveryTime;

    public String getNormalizedSmsStatus() {
        return smsStatus == null ? null : smsStatus.trim().toUpperCase();
    }

    public SmsStatus getSmsStatusEnum() {
        return SmsStatus.fromValue(getNormalizedSmsStatus());
    }
}
