package com.tcs.sms.callbackservice.constants;

public final class SqlConstants {

    public static final String FIND_CERSAI_BY_SMS_REF_ID =
            "SELECT SMS_REF_ID, MOBILE_NO, SMS_SENT_STATUS " +
            "FROM CERSAI_BULK_SEARCH_ENQUIRY " +
            "WHERE SMS_REF_ID = :smsRefId";

    public static final String UPSERT_SMS_TRANSACTION =
            "MERGE INTO SMS_TRANSACTION target " +
            "USING (" +
            "    SELECT " +
            "        :smsRefId AS SMS_REF_ID, " +
            "        :mobileNo AS MOBILE_NO, " +
            "        :smsStatus AS SMS_STATUS, " +
            "        :errorCode AS ERROR_CODE, " +
            "        :errorDesc AS ERROR_DESC, " +
            "        :deliveryTime AS DELIVERY_TIME, " +
            "        :callbackReceivedTime AS CALLBACK_RECEIVED_TIME, " +
            "        :lastUpdatedTimestamp AS LAST_UPDATED_TIMESTAMP " +
            "    FROM DUAL" +
            ") source " +
            "ON (target.SMS_REF_ID = source.SMS_REF_ID) " +
            "WHEN MATCHED THEN UPDATE SET " +
            "    target.MOBILE_NO = source.MOBILE_NO, " +
            "    target.SMS_STATUS = source.SMS_STATUS, " +
            "    target.ERROR_CODE = source.ERROR_CODE, " +
            "    target.ERROR_DESC = source.ERROR_DESC, " +
            "    target.DELIVERY_TIME = source.DELIVERY_TIME, " +
            "    target.CALLBACK_RECEIVED_TIME = source.CALLBACK_RECEIVED_TIME, " +
            "    target.LAST_UPDATED_TIMESTAMP = source.LAST_UPDATED_TIMESTAMP " +
            "WHERE target.DELIVERY_TIME IS NULL " +
            "   OR source.DELIVERY_TIME >= target.DELIVERY_TIME " +
            "WHEN NOT MATCHED THEN INSERT (" +
            "    SMS_REF_ID, MOBILE_NO, SMS_STATUS, ERROR_CODE, ERROR_DESC, " +
            "    DELIVERY_TIME, CALLBACK_RECEIVED_TIME, LAST_UPDATED_TIMESTAMP" +
            ") VALUES (" +
            "    source.SMS_REF_ID, source.MOBILE_NO, source.SMS_STATUS, " +
            "    source.ERROR_CODE, source.ERROR_DESC, source.DELIVERY_TIME, " +
            "    source.CALLBACK_RECEIVED_TIME, source.LAST_UPDATED_TIMESTAMP" +
            ")";

    public static final String INSERT_CALLBACK_AUDIT =
            "INSERT INTO SMS_CALLBACK_AUDIT (" +
            "    SMS_REF_ID, MOBILE_NO, SMS_STATUS, ERROR_CODE, ERROR_DESC, " +
            "    DELIVERY_TIME, SMS_SENT_STATUS_AT_CALLBACK, SENT_STATUS_MISMATCH, " +
            "    EVENT_TYPE, RECORD_FOUND, TRANSACTION_UPDATED, CORRELATION_ID, RECEIVED_AT" +
            ") VALUES (" +
            "    :smsRefId, :mobileNo, :smsStatus, :errorCode, :errorDesc, " +
            "    :deliveryTime, :smsSentStatusAtCallback, :sentStatusMismatch, " +
            "    :eventType, :recordFound, :transactionUpdated, :correlationId, :receivedAt" +
            ")";

    private SqlConstants() {
    }
}
