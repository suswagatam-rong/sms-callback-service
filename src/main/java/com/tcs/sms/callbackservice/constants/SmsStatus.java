package com.tcs.sms.callbackservice.constants;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public enum SmsStatus {

    SUBMITTED(1),
    SENT(2),
    DELIVERED(3),
    FAILED(4),
    EXPIRED(5),
    REJECTED(6);

    private static final Map<String, SmsStatus> LOOKUP;
    private static final Set<String> ALLOWED_VALUES;

    static {
        Map<String, SmsStatus> lookup = new HashMap<String, SmsStatus>();
        Set<String> allowed = new HashSet<String>();
        for (SmsStatus status : values()) {
            lookup.put(status.name(), status);
            allowed.add(status.name());
        }
        LOOKUP = Collections.unmodifiableMap(lookup);
        ALLOWED_VALUES = Collections.unmodifiableSet(allowed);
    }

    private final int order;

    SmsStatus(int order) {
        this.order = order;
    }

    public int getOrder() {
        return order;
    }

    public static boolean isAllowed(String value) {
        return value != null && ALLOWED_VALUES.contains(value.toUpperCase());
    }

    public static SmsStatus fromValue(String value) {
        if (value == null) {
            return null;
        }
        return LOOKUP.get(value.toUpperCase());
    }

    public static Set<String> allowedValues() {
        return ALLOWED_VALUES;
    }

    public boolean isTerminal() {
        return this == DELIVERED || this == FAILED || this == EXPIRED || this == REJECTED;
    }

    public boolean shouldOverwrite(SmsStatus current) {
        if (current == null) {
            return true;
        }
        if (this == current) {
            return false;
        }
        if (current.isTerminal()) {
            return this.order > current.order;
        }
        return this.order >= current.order;
    }
}
