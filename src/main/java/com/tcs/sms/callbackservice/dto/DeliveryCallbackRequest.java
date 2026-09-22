package com.tcs.sms.callbackservice.dto;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.validation.NotFutureTimestamp;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@ApiModel(description = "Delivery Callback Request DTO")
@Data
public class DeliveryCallbackRequest {

    @NotBlank(message = "Missing mandatory parameter umid")
    @Size(max = 100, message = "umid must not exceed 100 characters")
    @Pattern(regexp = "^[a-zA-Z0-9]+$", message = "umid must be alphanumeric")
    private String umid;

    @Pattern(regexp = "^(?:\\+?91[-\\s]?)?(?:0)?[6-9]\\d{9}$", message = "mobile must be a valid Indian mobile number (e.g. 9876543210, +91 9876543210 or 0 9876543210)")
    @Size(min = 10, max = 13, message = "mobile must be between 10 and 13 digits after formatting")
    private String mobile;

    @NotBlank(message = "Missing mandatory parameter sms_status")
    @Pattern(regexp = "^(?i)(SUBMITTED|SENT|DELIVERED|FAILED|EXPIRED|REJECTED)$", message = "sms_status must be one of...")
    private String smsStatus;

    @NotBlank(message = "Missing mandatory parameter error_code")
    @Size(max = 20, message = "error_code must not exceed 20 characters")
    @Pattern(regexp = "^[0-9]+$", message = "error_code must be numeric")
    private String errorCode;

    @NotBlank(message = "Missing mandatory parameter error_desc")
    @Size(max = 500, message = "error_desc must not exceed 500 characters")
    @Pattern(regexp = "^(?!.*^[\\s_]+$)[a-zA-Z0-9_\\s]+$", message = "error_desc must contain at least one alphanumeric character")
    private String errorDesc;

    @NotBlank(message = "Missing mandatory parameter delivery_time")
    @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$", message = "delivery_time must be in format yyyy-MM-dd HH:mm:ss")
    @NotFutureTimestamp(message = "delivery_time cannot be in the future")
    private String deliveryTime;

    @ApiModelProperty(hidden = true)
    public String getNormalizedSmsStatus() {
        return smsStatus == null ? null : smsStatus.trim().toUpperCase();
    }

    @ApiModelProperty(hidden = true)
    public SmsStatus getSmsStatusEnum() {
        return SmsStatus.fromValue(getNormalizedSmsStatus());
    }

    @ApiModelProperty(hidden = true)
    public void setMobile(String mobile) {
        this.mobile = (mobile == null) ? null : mobile.trim().replaceAll("[\\s-]", "");
    }

    @ApiModelProperty(hidden = true)
    public void setErrorDesc(String errorDesc) {
        this.errorDesc = (errorDesc != null) ? errorDesc.trim() : null;
    }
}
