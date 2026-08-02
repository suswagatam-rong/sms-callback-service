package com.tcs.sms.callbackservice.constants;

public final class SqlConstants {

    public static final String SMS_TRANSACTION_TABLE = "SMS_TRANSACTION";

    public static final String FIND_BY_UMID = "SELECT UMID, MOBILE, DELIVERY_STATUS, ERROR_CODE, ERROR_DESC, "
            + "DELIVERY_TIME, CALLBACK_RECEIVED_TIME, LAST_UPDATED_TIMESTAMP "
            + "FROM " + SMS_TRANSACTION_TABLE + " WHERE UMID = :umid";

    public static final String UPDATE_DELIVERY_STATUS = "UPDATE " + SMS_TRANSACTION_TABLE + " SET "
            + "DELIVERY_STATUS = :deliveryStatus, "
            + "ERROR_CODE = :errorCode, "
            + "ERROR_DESC = :errorDesc, "
            + "DELIVERY_TIME = :deliveryTime, "
            + "CALLBACK_RECEIVED_TIME = :callbackReceivedTime, "
            + "LAST_UPDATED_TIMESTAMP = :lastUpdatedTimestamp "
            + "WHERE UMID = :umid";

    public static final String INSERT_CALLBACK_AUDIT = "INSERT INTO SMS_CALLBACK_AUDIT "
            + "(UMID, SMS_STATUS, ERROR_CODE, ERROR_DESC, DELIVERY_TIME, CORRELATION_ID, "
            + "SOURCE_DATABASE, RECORD_FOUND, UPDATED, RECEIVED_AT) "
            + "VALUES (:umid, :smsStatus, :errorCode, :errorDesc, :deliveryTime, :correlationId, "
            + ":sourceDatabase, :recordFound, :updated, :receivedAt)";

    private SqlConstants() {
    }
}
