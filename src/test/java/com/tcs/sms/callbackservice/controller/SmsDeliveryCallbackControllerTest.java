package com.tcs.sms.callbackservice.controller;

import com.tcs.sms.callbackservice.config.ExecutorConfig;
import com.tcs.sms.callbackservice.config.SecurityConfig;
import com.tcs.sms.callbackservice.service.SmsDeliveryCallbackService;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SmsDeliveryCallbackController.class)
@Import({
        SecurityConfig.class,
		        ExecutorConfig.class
})
@ActiveProfiles("test")
class SmsDeliveryCallbackControllerTest {

    private static final String CALLBACK_URL =
            "/sms/callback/delivery";

    private static final String USERNAME =
            "gateway";

    private static final String PASSWORD =
            "testpassword";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SmsDeliveryCallbackService smsDeliveryCallbackService;

    @Test
    void shouldReturnSuccessForValidCallback() throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "9876543210")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isOk())
                .andExpect(
                        content().contentType(
                                "text/plain;charset=UTF-8"
                        )
                )
                .andExpect(content().string("success"));

        verify(smsDeliveryCallbackService)
                .processCallback(any());
    }

    @Test
    void shouldReturnUnauthorizedForInvalidCredentials()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, "wrong"))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "9876543210")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(smsDeliveryCallbackService);
    }

    @Test
    void shouldReturnBadRequestWhenUmidIsMissing()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("mobile", "9876543210")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isBadRequest())
                .andExpect(
                        content().string(
                                "Missing mandatory parameter umid"
                        )
                );

        verifyNoInteractions(smsDeliveryCallbackService);
    }

    @Test
    void shouldReturnBadRequestForInvalidSmsStatus()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "9876543210")
                        .param("sms_status", "INVALID")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isBadRequest())
                .andExpect(
                        content().string(
                                "sms_status must be one of " +
                                "SUBMITTED, SENT, DELIVERED, FAILED, " +
                                "EXPIRED, REJECTED"
                        )
                );

        verifyNoInteractions(smsDeliveryCallbackService);
    }

    @Test
    void shouldReturnBadRequestForInvalidDeliveryTime()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "9876543210")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "31-07-2026 11:30:54"
                        )
        )
                .andExpect(status().isBadRequest())
                .andExpect(
                        content().string(
                                "delivery_time must be in format " +
                                "yyyy-MM-dd HH:mm:ss"
                        )
                );

        verifyNoInteractions(smsDeliveryCallbackService);
    }

    @Test
    void shouldReturnBadRequestForInvalidMobile()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "abcdef")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isBadRequest())
                .andExpect(
                        content().string(
                                "mobile must be numeric and between " +
                                "10 and 15 digits"
                        )
                );

        verifyNoInteractions(smsDeliveryCallbackService);
    }

    @Test
    void shouldAllowCallbackWithoutMobile()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isOk());

        verify(smsDeliveryCallbackService)
                .processCallback(any());
    }

    @Test
    void shouldReturnBadRequestWhenErrorCodeIsMissing()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "9876543210")
                        .param("sms_status", "DELIVERED")
                        .param("error_desc", "SUCCESS")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isBadRequest())
                .andExpect(
                        content().string(
                                "Missing mandatory parameter error_code"
                        )
                );

        verifyNoInteractions(smsDeliveryCallbackService);
    }

    @Test
    void shouldReturnBadRequestWhenErrorDescriptionIsMissing()
            throws Exception {

        mockMvc.perform(
                post(CALLBACK_URL)
                        .with(httpBasic(USERNAME, PASSWORD))
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .param("umid", "SBI98374928374")
                        .param("mobile", "9876543210")
                        .param("sms_status", "DELIVERED")
                        .param("error_code", "000")
                        .param(
                                "delivery_time",
                                "2026-07-31 11:30:54"
                        )
        )
                .andExpect(status().isBadRequest())
                .andExpect(
                        content().string(
                                "Missing mandatory parameter error_desc"
                        )
                );

        verifyNoInteractions(smsDeliveryCallbackService);
    }
}
