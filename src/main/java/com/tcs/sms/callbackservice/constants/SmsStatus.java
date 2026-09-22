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
    EXPIRED(4),
    REJECTED(4);

    private final int priority;

    SmsStatus(int priority) {
        this.priority = priority;
    }

    public int getPriority() {
        return this.priority;
    }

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

    public static boolean isAllowed(String value) {
        return value != null &&
                ALLOWED_VALUES.contains(value.trim().toUpperCase());
    }

    public static SmsStatus fromValue(String value) {
        if (value == null) {
            return null;
        }
        return LOOKUP.get(value.trim().toUpperCase());
    }

    public static Set<String> allowedValues() {
        return ALLOWED_VALUES;
    }

    public boolean isTerminal() {
        return this == DELIVERED
                || this == FAILED
                || this == EXPIRED
                || this == REJECTED;
    }

    /**
     * Checks if this status is strictly higher priority than another.
     */
    public boolean isHigherPriorityThan(SmsStatus other) {
        if (other == null) return true;
        return this.priority > other.priority;
    }

    /**
     * Checks if this status is equal or higher priority than another.
     */
    public boolean isEqualOrHigherPriorityThan(SmsStatus other) {
        if (other == null) return true;
        return this.priority >= other.priority;
    }
}
