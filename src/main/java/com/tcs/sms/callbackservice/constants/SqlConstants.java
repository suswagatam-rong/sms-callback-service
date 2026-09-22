package com.tcs.sms.callbackservice.constants;

public final class SqlConstants {

    private SqlConstants() {
    }

    public static final String FIND_RECORD_BY_SMS_REF_ID = "SELECT SMS_REF_ID, MOBILE_NO, SMS_SENT_STATUS FROM CERSAI_BULK_SEARCH_ENQUIRY WHERE SMS_REF_ID = :smsRefId";

    public static final String INSERT_SMS_TRANSACTION = "INSERT INTO SMS_TRANSACTION (SMS_REF_ID, REGISTERED_MOBILE_NO, CALLBACK_MOBILE_NO, MOBILE_NUMBER_MISMATCH, "
            +
            "SMS_STATUS, ERROR_CODE, ERROR_DESC, DELIVERY_TIME, CALLBACK_RECEIVED_TIME, LAST_UPDATED_TIMESTAMP) " +
            "VALUES (:smsRefId, :registeredMobileNo, :callbackMobileNo, :mobileNumberMismatch, :smsStatus, " +
            ":errorCode, :errorDesc, :deliveryTime, :callbackReceivedTime, :lastUpdatedTimestamp)";

    public static final String UPDATE_SMS_TRANSACTION = "UPDATE SMS_TRANSACTION SET REGISTERED_MOBILE_NO = :registeredMobileNo, "
            +
            "CALLBACK_MOBILE_NO = :callbackMobileNo, MOBILE_NUMBER_MISMATCH = :mobileNumberMismatch, " +
            "SMS_STATUS = :smsStatus, ERROR_CODE = :errorCode, ERROR_DESC = :errorDesc, " +
            "DELIVERY_TIME = :deliveryTime, CALLBACK_RECEIVED_TIME = :callbackReceivedTime, " +
            "LAST_UPDATED_TIMESTAMP = :lastUpdatedTimestamp WHERE SMS_REF_ID = :smsRefId";

    public static final String FIND_SMS_BY_UMID = "SELECT SMS_REF_ID, REGISTERED_MOBILE_NO, CALLBACK_MOBILE_NO, MOBILE_NUMBER_MISMATCH, "
            +
            "SMS_STATUS, ERROR_CODE, ERROR_DESC, DELIVERY_TIME, CALLBACK_RECEIVED_TIME, LAST_UPDATED_TIMESTAMP " +
            "FROM SMS_TRANSACTION WHERE SMS_REF_ID = :smsRefId";

    public static final String INSERT_CALLBACK_AUDIT = "INSERT INTO SMS_CALLBACK_AUDIT (SMS_REF_ID, REGISTERED_MOBILE_NO, CALLBACK_MOBILE_NO, MOBILE_NUMBER_MISMATCH, "
            +
            "SMS_STATUS, ERROR_CODE, ERROR_DESC, DELIVERY_TIME, SMS_SENT_STATUS_AT_CALLBACK, SENT_STATUS_MISMATCH, " +
            "EVENT_TYPE, RECORD_FOUND, TRANSACTION_UPDATED, CORRELATION_ID, RECEIVED_AT) " +
            "VALUES (:smsRefId, :registeredMobileNo, :callbackMobileNo, :mobileNumberMismatch, :smsStatus, " +
            ":errorCode, :errorDesc, :deliveryTime, :smsSentStatusAtCallback, :sentStatusMismatch, :eventType, " +
            ":recordFound, :transactionUpdated, :correlationId, :receivedAt)";
}
