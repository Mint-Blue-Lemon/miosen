package com.eighteenChen.enums;

/**
 * 通知渠道枚举
 */
public enum NotifyChannel {

    /** 站内信 */
    SITE("site"),
    /** 邮件 */
    EMAIL("email"),
    /** 短信 */
    SMS("sms");

    private final String value;

    NotifyChannel(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
