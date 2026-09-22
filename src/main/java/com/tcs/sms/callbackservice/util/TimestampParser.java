package com.tcs.sms.callbackservice.util;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class TimestampParser {

    private static final DateTimeFormatter DELIVERY_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimestampParser() {
    }

    public static Timestamp parseDeliveryTime(String deliveryTime) {
        try {
            LocalDateTime localDateTime = LocalDateTime.parse(deliveryTime, DELIVERY_TIME_FORMAT);
            return Timestamp.valueOf(localDateTime);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("delivery_time must be in format yyyy-MM-dd HH:mm:ss");
        }
    }

    public static boolean isFuture(String deliveryTime) {
        if (deliveryTime == null || deliveryTime.trim().isEmpty()) {
            return false;
        }
        try {
            return LocalDateTime.parse(deliveryTime.trim(), DELIVERY_TIME_FORMAT)
                    .isAfter(LocalDateTime.now());
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    public static Timestamp now() {
        return new Timestamp(System.currentTimeMillis());
    }
}
