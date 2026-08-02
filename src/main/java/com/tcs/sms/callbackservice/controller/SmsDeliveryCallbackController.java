package com.tcs.sms.callbackservice.controller;

import com.tcs.sms.callbackservice.constants.AppConstants;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.service.SmsDeliveryCallbackService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

@RestController
@Validated
public class SmsDeliveryCallbackController {

    private final SmsDeliveryCallbackService smsDeliveryCallbackService;

    public SmsDeliveryCallbackController(SmsDeliveryCallbackService smsDeliveryCallbackService) {
        this.smsDeliveryCallbackService = smsDeliveryCallbackService;
    }

    @ModelAttribute
    public DeliveryCallbackRequest bindDeliveryCallbackRequest(
            @RequestParam("umid") String umid,
            @RequestParam(value = "mobile", required = false) String mobile,
            @RequestParam("sms_status") String smsStatus,
            @RequestParam("error_code") String errorCode,
            @RequestParam("error_desc") String errorDesc,
            @RequestParam("delivery_time") String deliveryTime) {

        DeliveryCallbackRequest request = new DeliveryCallbackRequest();
        request.setUmid(umid);
        request.setMobile(mobile);
        request.setSmsStatus(smsStatus);
        request.setErrorCode(errorCode);
        request.setErrorDesc(errorDesc);
        request.setDeliveryTime(deliveryTime);
        return request;
    }

    @PostMapping(
            value = "/sms/callback/delivery",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> handleDeliveryCallback(@Valid @ModelAttribute DeliveryCallbackRequest request) {
        smsDeliveryCallbackService.processCallback(request);
        return ResponseEntity.ok(AppConstants.SUCCESS_RESPONSE);
    }
}
