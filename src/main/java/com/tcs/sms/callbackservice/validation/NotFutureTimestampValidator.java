package com.tcs.sms.callbackservice.validation;

import com.tcs.sms.callbackservice.util.TimestampParser;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.format.DateTimeFormatter;

public class NotFutureTimestampValidator implements ConstraintValidator<NotFutureTimestamp, String> {

    @SuppressWarnings("unused")
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.trim().isEmpty()) {
            return true;
        }
        return !TimestampParser.isFuture(value);
    }

    @Override
    public void initialize(NotFutureTimestamp constraintAnnotation) {
    }
}
