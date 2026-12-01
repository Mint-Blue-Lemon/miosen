package com.eighteenChen.service.channel;

import com.eighteenChen.config.AliyunSmsProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SmsChannelHandlerTest {

    @Test
    void shouldFailWhenSmsProviderIsNotConfigured() {
        AliyunSmsProperties properties = new AliyunSmsProperties();
        SmsChannelHandler handler = new SmsChannelHandler(properties);

        ChannelSendResult result = handler.send(new ChannelMessage(
                "ACCOUNT_NOTICE", "sms", "+12025550120",
                "Account notice", "done", null, null, "{}"));

        assertFalse(result.success());
        assertEquals("SMS_CREDENTIALS_MISSING", result.code());
    }
}
