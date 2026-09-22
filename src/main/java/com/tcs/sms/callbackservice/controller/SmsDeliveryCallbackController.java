package com.tcs.sms.callbackservice.controller;

import com.tcs.sms.callbackservice.constants.AppConstants;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.service.SmsDeliveryCallbackService;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import springfox.documentation.annotations.ApiIgnore;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

@RestController
@Validated
@Slf4j
public class SmsDeliveryCallbackController {

    private final SmsDeliveryCallbackService smsDeliveryCallbackService;

    public SmsDeliveryCallbackController(SmsDeliveryCallbackService smsDeliveryCallbackService) {
        this.smsDeliveryCallbackService = smsDeliveryCallbackService;
    }

    @ModelAttribute("deliveryCallbackRequest")
    @ApiIgnore
    public DeliveryCallbackRequest deliveryCallbackRequest(@RequestParam("umid") String umid,
            @RequestParam(value = "mobile", required = false) String mobile,
            @RequestParam("sms_status") String smsStatus, @RequestParam("error_code") String errorCode,
            @RequestParam("error_desc") String errorDesc, @RequestParam("delivery_time") String deliveryTime) {

        DeliveryCallbackRequest request = new DeliveryCallbackRequest();
        request.setUmid(umid);
        request.setMobile(mobile);
        request.setSmsStatus(smsStatus);
        request.setErrorCode(errorCode);
        request.setErrorDesc(errorDesc);
        request.setDeliveryTime(deliveryTime);
        return request;
    }

    @PostMapping(value = "/sms/callback/delivery", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    @ApiOperation(value = "Receive SMS Delivery Callback", notes = "Processes the delivery status of an SMS")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "umid", value = "Unique Message ID", required = true, dataType = "string", paramType = "form", example = "312511211647498"),
            @ApiImplicitParam(name = "mobile", value = "Mobile number", required = false, dataType = "string", paramType = "form", example = "+91876543021"),
            @ApiImplicitParam(name = "sms_status", value = "SMS Status", required = true, dataType = "string", paramType = "form", allowableValues = "SUBMITTED"),
            @ApiImplicitParam(name = "error_code", value = "Error Code", required = true, dataType = "string", paramType = "form", example = "200"),
            @ApiImplicitParam(name = "error_desc", value = "Error Description", required = true, dataType = "string", paramType = "form", example = "NO_ERROR"),
            @ApiImplicitParam(name = "delivery_time", value = "Delivery Timestamp", required = true, dataType = "string", paramType = "form", example = "202")
    })
    public ResponseEntity<String> handleDeliveryCallback(
            @Valid @ModelAttribute("deliveryCallbackRequest") DeliveryCallbackRequest request, BindingResult result) {

        if (result.hasErrors()) {
            String errorMessage = result.getFieldError() != null ? result.getFieldError().getDefaultMessage()
                    : "Validation failed";
            return ResponseEntity.badRequest().body(errorMessage);
        }

        smsDeliveryCallbackService.processCallback(request);
        return ResponseEntity.ok(AppConstants.SUCCESS_RESPONSE);
    }
}
