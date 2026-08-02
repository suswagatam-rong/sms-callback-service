package com.tcs.sms.callbackservice.controller;

import com.tcs.sms.callbackservice.config.TestDatabaseInitializerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabaseInitializerConfig.class)
class SmsDeliveryCallbackControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        @Qualifier("db2JdbcTemplate")
        private NamedParameterJdbcTemplate db2JdbcTemplate;

        @BeforeEach
        void setUp() {
                db2JdbcTemplate.update("DELETE FROM SMS_TRANSACTION WHERE UMID = :umid",
                                new MapSqlParameterSource("umid", "SBI98374928374"));
                db2JdbcTemplate.update(
                                "INSERT INTO SMS_TRANSACTION (UMID, MOBILE, DELIVERY_STATUS, ERROR_CODE, ERROR_DESC) "
                                                + "VALUES (:umid, :mobile, :status, :errorCode, :errorDesc)",
                                new MapSqlParameterSource()
                                                .addValue("umid", "SBI98374928374")
                                                .addValue("mobile", "9876543210")
                                                .addValue("status", "SENT")
                                                .addValue("errorCode", "000")
                                                .addValue("errorDesc", "SUCCESS"));
        }

        @Test
        void shouldProcessValidCallback() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "testpassword"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("umid", "SBI98374928374")
                                .param("mobile", "9876543210")
                                .param("sms_status", "DELIVERED")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "2026-07-31 11:30:54"))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                                .andExpect(content().string("success"));
        }

        @Test
        void shouldReturnBadRequestWhenMandatoryParameterMissing() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "testpassword"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("sms_status", "DELIVERED")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "2026-07-31 11:30:54"))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().string("Missing mandatory parameter umid"));
        }

        @Test
        void shouldReturnUnauthorizedForInvalidCredentials() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "wrong"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("umid", "SBI98374928374")
                                .param("sms_status", "DELIVERED")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "2026-07-31 11:30:54"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void shouldReturnSuccessWhenUmidNotFound() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "testpassword"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("umid", "UNKNOWN-UMID")
                                .param("sms_status", "DELIVERED")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "2026-07-31 11:30:54"))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                                .andExpect(content().string("success"));
        }

        @Test
        void shouldReturnBadRequestForInvalidSmsStatus() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "testpassword"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("umid", "SBI98374928374")
                                .param("sms_status", "INVALID")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "2026-07-31 11:30:54"))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                                .andExpect(content().string(
                                                "sms_status must be one of SUBMITTED, SENT, DELIVERED, FAILED, EXPIRED, REJECTED"));
        }

        @Test
        void shouldReturnBadRequestForInvalidDeliveryTimeFormat() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "testpassword"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("umid", "SBI98374928374")
                                .param("sms_status", "DELIVERED")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "31-07-2026 11:30:54"))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                                .andExpect(content().string("delivery_time must be in format yyyy-MM-dd HH:mm:ss"));
        }

        @Test
        void shouldReturnBadRequestForInvalidMobileFormat() throws Exception {
                mockMvc.perform(post("/sms/callback/delivery")
                                .with(httpBasic("gateway", "testpassword"))
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("umid", "SBI98374928374")
                                .param("mobile", "abcdef")
                                .param("sms_status", "DELIVERED")
                                .param("error_code", "000")
                                .param("error_desc", "SUCCESS")
                                .param("delivery_time", "2026-07-31 11:30:54"))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                                .andExpect(content().string("mobile must be numeric and between 10 and 15 digits"));
        }
}
